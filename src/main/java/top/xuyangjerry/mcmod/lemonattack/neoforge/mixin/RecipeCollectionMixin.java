package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.stats.RecipeBook;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.ShapedComponentsRecipe;

// 原版配方书的“能否合成”（决定按钮亮框/红框、只显示可合成过滤）只看 item id，
// StackedContents 忽略物品组件。这里对整个 collection 逐条判定：
// 带组件的配方用真实物品匹配，其余条目仍走原版 handler.canCraft。
@Mixin(RecipeCollection.class)
public class RecipeCollectionMixin {
    @Shadow
    @Final
    private List<RecipeHolder<?>> recipes;

    @Shadow
    @Final
    private Set<RecipeHolder<?>> craftable;

    @Shadow
    @Final
    private Set<RecipeHolder<?>> fitsDimensions;

    @Inject(method = "canCraft", at = @At("HEAD"), cancellable = true)
    private void lemonattack$canCraft(StackedContents handler, int width, int height, RecipeBook book, CallbackInfo ci) {
        if (this.recipes.isEmpty()) {
            return;
        }
        // 只有 collection 里存在带组件的配方时才接管，否则完全交给原版
        boolean anyComponentRecipe = this.recipes.stream()
                .anyMatch(holder -> holder.value() instanceof ShapedComponentsRecipe);
        if (!anyComponentRecipe) {
            return;
        }

        List<ItemStack> pool = buildPool();
        for (RecipeHolder<?> holder : this.recipes) {
            boolean fits = holder.value().canCraftInDimensions(width, height) && book.contains(holder);
            if (fits) {
                this.fitsDimensions.add(holder);
            } else {
                this.fitsDimensions.remove(holder);
            }

            boolean canMake;
            if (holder.value() instanceof ShapedComponentsRecipe shaped) {
                // 用真实物品（保留组件）逐个消耗判断，每条配方用一份独立副本
                canMake = fits && hasAllIngredients(shaped, new ArrayList<>(pool));
            } else {
                canMake = fits && handler.canCraft(holder.value(), null);
            }
            if (canMake) {
                this.craftable.add(holder);
            } else {
                this.craftable.remove(holder);
            }
        }
        ci.cancel();
    }

    // 背包 + 副手 + 合成格里现有的真实物品
    private static List<ItemStack> buildPool() {
        Player player = Minecraft.getInstance().player;
        List<ItemStack> pool = new ArrayList<>();
        if (player == null) {
            return pool;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty()) {
                pool.add(stack.copy());
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty()) {
                pool.add(stack.copy());
            }
        }
        if (player.containerMenu instanceof RecipeBookMenu<?, ?> menu) {
            int gridSize = Math.min(menu.getSize(), menu.getGridWidth() * menu.getGridHeight());
            for (int i = 0; i < gridSize; i++) {
                ItemStack stack = player.containerMenu.getSlot(i).getItem();
                if (!stack.isEmpty()) {
                    pool.add(stack.copy());
                }
            }
        }
        return pool;
    }

    private static boolean hasAllIngredients(ShapedComponentsRecipe recipe, List<ItemStack> pool) {
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.getItems().length == 0) {
                continue;
            }
            boolean found = false;
            for (ItemStack stack : pool) {
                if (stack.isEmpty()) {
                    continue;
                }
                if (ingredient.test(stack)) {
                    // 一份材料只消耗一个，一摞能供应多份（例如 3 份柠檬来自同一摞）
                    stack.shrink(1);
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }
}
