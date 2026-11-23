package net.gasharaujo.pylonintegrations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.gasharaujo.pylonintegrations.CogwheelOrbit;
import net.gasharaujo.pylonintegrations.CogwheelRenderState;
import net.gasharaujo.pylonintegrations.CreateMachine;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.CrushingWheelRenderState;
import net.gasharaujo.pylonintegrations.MachineUpgradeDisplay;
import net.gasharaujo.pylonintegrations.Platform;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.gasharaujo.superpylons.client.SuperPylonRenderer.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = SuperPylonRenderer.class, remap = false)
abstract class PylonRendererMixin {
    @Redirect(method = "extractRenderState(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
        at = @At(value = "INVOKE", target = "Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;getInstalledUpgrades()Ljava/util/List;"))
    private List<PylonUpgrade> gspi$displayMachine(SuperPylonBlockEntity pylon) {
        var upgrades = pylon.getInstalledUpgrades();
        if (!MachineUpgradeDisplay.modelStamps()) return upgrades;
        var machine = CreateProcessing.installedMachine(pylon);
        if (machine.isEmpty()) return upgrades;
        var kind = CreateMachine.of(machine);
        var minecraft = Minecraft.getInstance();
        var modelId = machine.get(DataComponents.ITEM_MODEL);
        if (modelId == null || minecraft.getResourceManager()
            .getResource(Identifier.fromNamespaceAndPath(modelId.getNamespace(), "items/" + modelId.getPath() + ".json")).isEmpty()) {
            // Create: Adapted can be installed without its separate client resource pack.
            if (kind == null) return upgrades;
            Item fallback = switch (kind) {
                case PRESS, COMPACTING -> Items.PISTON;
                case MIXER -> Items.CAULDRON;
                case SPOUT -> Items.HOPPER;
                case FAN -> Items.WIND_CHARGE;
                case DEPLOYER -> Items.STICKY_PISTON;
                case CRUSHING_WHEEL -> Items.GRINDSTONE;
                case MILLSTONE -> Items.STONECUTTER;
                case SAW -> Items.IRON_AXE;
                case SANDPAPER -> machine.is(Platform.item("create:red_sand_paper").getItem()) ? Items.DYE.red() : Items.PAPER;
            };
            machine = new ItemStack(fallback);
        }
        var model = kind == CreateMachine.CRUSHING_WHEEL ? new CrushingWheelRenderState() : new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(model, machine, ItemDisplayContext.NONE, pylon.getLevel(), null, 0);
        return new MachineUpgradeDisplay(upgrades, model);
    }

    @Inject(method = "extractRenderState(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("RETURN"))
    private void gspi$cogwheelModel(SuperPylonBlockEntity entity, State state, float partial, Vec3 camera,
                                    CrumblingOverlay breaking, CallbackInfo callback) {
        var orbit = (CogwheelRenderState) (Object) state;
        var model = orbit.gspi$cogwheel();
        ItemStack item = CreateProcessing.isAuxiliary(entity) ? Platform.item("create:cogwheel") : ItemStack.EMPTY;
        var minecraft = Minecraft.getInstance();
        if (!item.isEmpty() && minecraft.getResourceManager().getResource(Identifier.parse("create:items/cogwheel.json")).isEmpty()) {
            item.set(DataComponents.ITEM_MODEL, Identifier.parse("gash_super_pylons_integrations:auxiliary_cogwheel"));
        }
        minecraft.getItemModelResolver().updateForTopItem(model, item, ItemDisplayContext.FIXED,
            entity.getLevel(), null, 0);
        boolean botania = CreateProcessing.isBotaniaAuxiliary(entity);
        var petals = orbit.gspi$petals();
        for (int index = 0; index < petals.length; index++) {
            minecraft.getItemModelResolver().updateForTopItem(petals[index], botania ? CogwheelOrbit.petal(index) : ItemStack.EMPTY,
                ItemDisplayContext.FIXED, entity.getLevel(), null, 0);
        }
    }

    @Inject(method = "submit(Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("RETURN"))
    private void gspi$cogwheelOrbit(State state, PoseStack pose, SubmitNodeCollector collector,
                                   CameraRenderState camera, CallbackInfo callback) {
        var orbit = (CogwheelRenderState) (Object) state;
        var model = orbit.gspi$cogwheel();
        if (!model.isEmpty()) CogwheelOrbit.draw(pose, state.ticks,
            () -> model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0));
        var petals = orbit.gspi$petals();
        if (!petals[0].isEmpty()) CogwheelOrbit.draw(pose, state.ticks,
            index -> petals[index].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0));
    }
}
