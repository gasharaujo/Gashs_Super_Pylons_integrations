package net.gasharaujo.pylonintegrations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.gasharaujo.pylonintegrations.CogwheelOrbit;
import net.gasharaujo.pylonintegrations.CreateMachine;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.MachineUpgradeDisplay;
import net.gasharaujo.pylonintegrations.Platform;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = SuperPylonRenderer.class, remap = false)
abstract class PylonRendererMixin {
    private static final String ITEM_RENDER_ARGS = "(Lnet/minecraft/world/item/ItemStack;" +
        "Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;" +
        "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V";

    @Redirect(method = "renderStamps", at = @At(value = "INVOKE",
        target = "Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;getInstalledUpgrades()Ljava/util/List;"))
    private static List<PylonUpgrade> gspi$displayMachine(SuperPylonBlockEntity pylon) {
        var upgrades = pylon.getInstalledUpgrades();
        if (!MachineUpgradeDisplay.modelStamps()) return upgrades;
        var machine = CreateProcessing.installedMachine(pylon);
        return machine.isEmpty() ? upgrades : new MachineUpgradeDisplay(upgrades, machine);
    }

    // Match the renderer signature on both Forge (SRG) and NeoForge (named).
    @Redirect(method = "renderStamps", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;*" + ITEM_RENDER_ARGS))
    private static void gspi$renderStampItem(ItemRenderer renderer, ItemStack item, ItemDisplayContext display,
                                             int light, int overlay, PoseStack pose, MultiBufferSource buffers,
                                             Level level, int seed) {
        if (display == ItemDisplayContext.NONE && CreateMachine.of(item) == CreateMachine.CRUSHING_WHEEL) {
            MachineUpgradeDisplay.orientCrushingWheel(pose);
        }
        renderer.renderStatic(item, display, light, overlay, pose, buffers, level, seed);
    }

    @Inject(method = "render(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void gspi$cogwheels(SuperPylonBlockEntity entity, float partial, PoseStack pose,
                                MultiBufferSource buffers, int light, int overlay, CallbackInfo callback) {
        var level = entity.getLevel();
        if (level == null) return;
        float ticks = (level.getGameTime() % 24000) + partial;
        var renderer = Minecraft.getInstance().getItemRenderer();
        if (CreateProcessing.isBotaniaAuxiliary(entity)) {
            CogwheelOrbit.draw(pose, ticks, index -> renderer.renderStatic(CogwheelOrbit.petal(index),
                ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0));
        } else if (CreateProcessing.isAuxiliary(entity)) {
            var cogwheel = Platform.item("create:cogwheel");
            if (!cogwheel.isEmpty()) CogwheelOrbit.draw(pose, ticks,
                () -> renderer.renderStatic(cogwheel, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0));
        }
    }
}
