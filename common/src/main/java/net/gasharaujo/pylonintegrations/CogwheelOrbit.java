package net.gasharaujo.pylonintegrations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public final class CogwheelOrbit {
    private static final int COGWHEELS = 3;

    private CogwheelOrbit() {}

    public static void draw(PoseStack pose, float ticks, Runnable drawItem) {
        float orbit = (ticks * 4.5F) % 360.0F;
        for (int index = 0; index < COGWHEELS; index++) {
            float angle = orbit + 360.0F * index / COGWHEELS;
            double radians = Math.toRadians(angle);
            pose.pushPose();
            pose.translate(0.5 + Math.cos(radians) * 0.30, 0.51 + Math.sin(radians * 2) * 0.075,
                0.5 + Math.sin(radians) * 0.30);
            pose.mulPose(Axis.YP.rotationDegrees(-angle));
            pose.mulPose(Axis.ZP.rotationDegrees(ticks * 13.0F + index * 45.0F));
            pose.scale(0.27F, 0.27F, 0.27F);
            drawItem.run();
            pose.popPose();
        }
    }
}
