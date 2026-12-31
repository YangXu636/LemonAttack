package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import com.mojang.blaze3d.shaders.Program;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Program.class)
abstract class SilkProgramMixin {
    // Modify only the standard chunk vertex path, before GLSL includes are expanded.
    @ModifyArg(method = "compileShaderInternal", index = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;process(Ljava/lang/String;)Ljava/util/List;"))
    private static String lemonattack$bendTerrain(String source) {
        String position = "vec3 pos = Position + ChunkOffset;";
        if (!source.contains(position) || !source.contains("void main() {")) return source;
        return source.replace("void main() {", """
                uniform vec4 LemonSilk;
                uniform vec3 LemonRight, LemonUp, LemonForward, LemonOffset;
                void main() {
                """).replace(position, position + """
                    if (LemonSilk.w != 0.0) {
                        vec3 v = pos + LemonOffset;
                        pos = vec3(dot(v,LemonRight),dot(v,LemonUp),dot(v,LemonForward));
                    }
                    """);
    }
}
