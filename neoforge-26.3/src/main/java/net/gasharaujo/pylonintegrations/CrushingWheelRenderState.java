package net.gasharaujo.pylonintegrations;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public final class CrushingWheelRenderState extends ItemStackRenderState {
    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline) {
        pose.pushPose();
        MachineUpgradeDisplay.orientCrushingWheel(pose);
        super.submit(pose, collector, light, overlay, outline);
        pose.popPose();
    }
}
