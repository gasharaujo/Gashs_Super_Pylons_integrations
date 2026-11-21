package net.gasharaujo.pylonintegrations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.gasharaujo.pylonintegrations.CogwheelOrbit;
import net.gasharaujo.pylonintegrations.CogwheelRenderState;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.Platform;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.gasharaujo.superpylons.client.SuperPylonRenderer.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = SuperPylonRenderer.class, remap = false)
abstract class PylonRendererMixin {
    @Inject(method = "extractRenderState(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("RETURN"))
    private void gspi$cogwheelModel(SuperPylonBlockEntity entity, State state, float partial, Vec3 camera,
                                    CrumblingOverlay breaking, CallbackInfo callback) {
        var model = ((CogwheelRenderState) (Object) state).gspi$cogwheel();
        ItemStack item = CreateProcessing.isAuxiliary(entity) ? Platform.item("create:cogwheel") : ItemStack.EMPTY;
        var minecraft = Minecraft.getInstance();
        if (!item.isEmpty() && minecraft.getResourceManager().getResource(Identifier.parse("create:items/cogwheel.json")).isEmpty()) {
            item.set(DataComponents.ITEM_MODEL, Identifier.parse("gash_super_pylons_integrations:auxiliary_cogwheel"));
        }
        minecraft.getItemModelResolver().updateForTopItem(model, item, ItemDisplayContext.FIXED,
            entity.getLevel(), null, 0);
    }

    @Inject(method = "submit(Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("RETURN"))
    private void gspi$cogwheelOrbit(State state, PoseStack pose, SubmitNodeCollector collector,
                                   CameraRenderState camera, CallbackInfo callback) {
        var model = ((CogwheelRenderState) (Object) state).gspi$cogwheel();
        if (!model.isEmpty()) CogwheelOrbit.draw(pose, state.ticks,
            () -> model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0));
    }
}
