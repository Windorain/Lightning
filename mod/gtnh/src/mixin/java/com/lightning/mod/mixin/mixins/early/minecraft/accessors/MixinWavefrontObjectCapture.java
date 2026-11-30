package com.lightning.mod.mixin.mixins.early.minecraft.accessors;

import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.client.model.obj.WavefrontObject;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lightning.mod.client.meshcapture.TessellatorCaptureState;

/**
 * 逐格捕获期间让 OBJ 模型重新经过 {@link Tessellator}。
 * <p>
 * Angelica 用 {@code @Overwrite} 把 {@link WavefrontObject#renderAll()} 换成了 GTNHLib 的 VBO 绘制：顶点只在
 * 第一次建缓冲时出现一次，之后只剩一次 GPU 绘制调用，捕获什么也看不到。于是凡是用 OBJ 模型的 TESR
 * （例如血魔法的血之祭坛）都会落成 {@code no_observable_geometry} 占位。这里在录制期间按 Forge 原版实现写顶点并
 * 取消后续逻辑；不在录制时完全不介入。
 * <p>
 * 注入点在 HEAD：注入器在所有 mixin 的合并（含 {@code @Overwrite}）之后应用，因此作用于最终的方法体。
 */
@Mixin(value = WavefrontObject.class, remap = false)
public abstract class MixinWavefrontObjectCapture {

    @Inject(method = "renderAll", at = @At("HEAD"), cancellable = true, require = 0)
    private void sde$tessellateDuringCapture(CallbackInfo ci) {
        if (!TessellatorCaptureState.isLegacyPerCellCapture()) {
            return;
        }
        WavefrontObject model = (WavefrontObject) (Object) this;
        // 图元模式取自模型分组：OBJ 的面可以是三角形也可以是四边形（解析器保证同一分组内一致），
        // 按错的模式组批会把顶点拼成错误的面。与 Forge 原版一样用最后一个分组的模式，没有分组时按三角形
        int drawMode = model.groupObjects.isEmpty() ? GL11.GL_TRIANGLES
            : model.groupObjects.get(model.groupObjects.size() - 1).glDrawingMode;
        Tessellator tessellator = Tessellator.instance;
        try {
            tessellator.startDrawing(drawMode);
        } catch (IllegalStateException alreadyDrawing) {
            // 外层正在用另一种图元批次组批，插入三角形会弄坏它：保持原有绘制
            return;
        }
        model.tessellateAll(tessellator);
        tessellator.draw();
        ci.cancel();
    }
}
