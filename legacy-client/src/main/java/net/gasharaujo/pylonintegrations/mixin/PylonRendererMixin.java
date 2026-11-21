package net.gasharaujo.pylonintegrations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.gasharaujo.pylonintegrations.CogwheelOrbit;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.Platform;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = SuperPylonRenderer.class, remap = false)
abstract class PylonRendererMixin {
    @Inject(method = "render(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void gspi$cogwheels(SuperPylonBlockEntity entity, float partial, PoseStack pose,
                                MultiBufferSource buffers, int light, int overlay, CallbackInfo callback) {
        var level = entity.getLevel();
        if (level == null || !CreateProcessing.isAuxiliary(entity)) return;
        var cogwheel = Platform.item("create:cogwheel");
        if (cogwheel.isEmpty()) return;
        float ticks = (level.getGameTime() % 24000) + partial;
        var renderer = Minecraft.getInstance().getItemRenderer();
        CogwheelOrbit.draw(pose, ticks,
            () -> renderer.renderStatic(cogwheel, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0));
    }
}
