package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.IngredientSpec;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.PotionValueOrder;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.ShapedComponentsRecipe;

// 带组件的有序配方（lemonattack:shaped_components）的配方书一键摆放：
// 按配方自己的 pattern 逐格摆放，材料用真实物品（保留组件），药水按等级→时长挑最便宜的。
// 不能走原版：原版 addItemToSlot 用 fromStackingIndex 造裸物品，组件会丢，匹配不上背包里的药水。
@Mixin(ServerPlaceRecipe.class)
public abstract class ServerPlaceRecipeMixin {
    @Shadow
    protected Inventory inventory;

    @Shadow
    protected RecipeBookMenu menu;

    @Shadow
    protected abstract void clearGrid();

    @Inject(method = "handleRecipeClicked", at = @At("HEAD"), cancellable = true)
    private void lemonattack$placeComponentsRecipe(RecipeHolder<?> recipe, boolean placeAll, CallbackInfo ci) {
        if (!(recipe.value() instanceof ShapedComponentsRecipe shaped) || this.inventory == null || this.menu == null) {
            return;
        }
        if (this.menu.getGridWidth() != 3 || this.menu.getGridHeight() != 3) {
            return;
        }

        this.clearGrid();

        List<String> pattern = trimPattern(shaped.patternStrings());
        Map<Character, IngredientSpec> keySpecs = shaped.keySpecs();
        List<ItemStack> taken = new ArrayList<>();
        Map<Integer, ItemStack> placements = new LinkedHashMap<>();

        int height = pattern.size();
        int width = pattern.stream().mapToInt(String::length).max().orElse(0);
        int rowOffset = (3 - height) / 2;
        int colOffset = (3 - width) / 2;

        boolean enough = true;
        for (int row = 0; row < height && enough; row++) {
            String line = pattern.get(row);
            for (int col = 0; col < line.length(); col++) {
                char ch = line.charAt(col);
                if (ch == ' ') {
                    continue;
                }
                IngredientSpec spec = keySpecs.get(ch);
                if (spec == null) {
                    continue;
                }
                Ingredient ingredient = spec.toIngredient();
                ItemStack stack = lemonattack$takeOne(ingredient::test, taken);
                if (stack.isEmpty()) {
                    enough = false;
                    break;
                }
                placements.put((row + rowOffset) * 3 + (col + colOffset), stack);
            }
        }

        if (!enough) {
            // 材料不足：退回去、清格，并主动下发幽灵配方（原版按 item id 判断会误认为能合）
            taken.stream().filter(stack -> !stack.isEmpty()).forEach(this.inventory::placeItemBackInInventory);
            this.clearGrid();
            if (this.inventory.player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientPlaceGhost(recipe).packet(serverPlayer));
            }
            ci.cancel();
            return;
        }

        placements.forEach(this::lemonattack$placeAt);
        this.menu.broadcastChanges();
        ci.cancel();
    }

    // 去掉 pattern 首尾的空行与空列
    private static List<String> trimPattern(List<String> pattern) {
        List<String> lines = new ArrayList<>(pattern);
        while (!lines.isEmpty() && lines.get(0).isBlank()) {
            lines.remove(0);
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isBlank()) {
            lines.remove(lines.size() - 1);
        }
        int minCol = Integer.MAX_VALUE;
        int maxCol = -1;
        for (String line : lines) {
            for (int i = 0; i < line.length(); i++) {
                if (line.charAt(i) != ' ') {
                    minCol = Math.min(minCol, i);
                    maxCol = Math.max(maxCol, i);
                }
            }
        }
        if (maxCol < 0) {
            return List.of();
        }
        List<String> trimmed = new ArrayList<>();
        for (String line : lines) {
            String padded = line + " ".repeat(Math.max(0, maxCol + 1 - line.length()));
            trimmed.add(padded.substring(minCol, maxCol + 1));
        }
        return trimmed;
    }

    // 从背包（含副手）里挑一个符合条件、且按 PotionValueOrder 排最靠前的真实物品，取出 1 个
    private ItemStack lemonattack$takeOne(java.util.function.Predicate<ItemStack> filter, List<ItemStack> taken) {
        ItemStack best = ItemStack.EMPTY;
        for (List<ItemStack> list : List.of(this.inventory.items, this.inventory.offhand)) {
            for (ItemStack stack : list) {
                if (!filter.test(stack)) {
                    continue;
                }
                if (best.isEmpty() || PotionValueOrder.LOW_TO_HIGH.compare(stack, best) < 0) {
                    best = stack;
                }
            }
        }
        if (best.isEmpty()) {
            taken.add(ItemStack.EMPTY);
            return ItemStack.EMPTY;
        }
        ItemStack one = best.copyWithCount(1);
        best.shrink(1);
        this.inventory.setChanged();
        taken.add(one);
        return one;
    }

    // 按 3x3 网格下标（0..8）放到对应的合成格
    private void lemonattack$placeAt(int gridIndex, ItemStack stack) {
        int resultSlot = this.menu.getResultSlotIndex();
        int seen = 0;
        for (int i = 0; i < this.menu.getSize(); i++) {
            if (i == resultSlot) {
                continue;
            }
            Slot slot = this.menu.getSlot(i);
            if (!(slot.container instanceof CraftingContainer)) {
                continue;
            }
            if (seen == gridIndex) {
                slot.set(stack);
                return;
            }
            seen++;
        }
    }

    // 幽灵配方包的小包装，避免在主逻辑里写长构造
    private record ClientPlaceGhost(RecipeHolder<?> recipe) {
        net.minecraft.network.protocol.Packet<?> packet(ServerPlayer player) {
            return new ClientboundPlaceGhostRecipePacket(player.containerMenu.containerId, this.recipe);
        }
    }
}
