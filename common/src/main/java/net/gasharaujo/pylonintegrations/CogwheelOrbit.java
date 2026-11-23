package net.gasharaujo.pylonintegrations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.world.item.ItemStack;

public final class CogwheelOrbit {
    private static final int COGWHEELS = 3;
    private static final List<String> PETALS = List.of("botania:white_petal", "botania:magenta_petal", "botania:light_blue_petal");

    private CogwheelOrbit() {}

    public static void draw(PoseStack pose, float ticks, Runnable drawItem) {
        draw(pose, ticks, index -> drawItem.run());
    }

    public static ItemStack petal(int index) { return Platform.item(PETALS.get(index)); }

    public static void draw(PoseStack pose, float ticks, IntConsumer drawItem) {
        float orbit = (ticks * 4.5F) % 360.0F;
        for (int index = 0; index < COGWHEELS; index++) {
            float angle = orbit + 360.0F * index / COGWHEELS;
            double radians = Math.toRadians(angle);
            pose.pushPose();
            pose.translate(0.5 + Math.cos(radians) * 0.30, 0.51 + Math.sin(radians * 2) * 0.075,
                0.5 + Math.sin(radians) * 0.30);
            Platform.rotate(pose, Axis.YP.rotationDegrees(-angle));
            Platform.rotate(pose, Axis.ZP.rotationDegrees(ticks * 13.0F + index * 45.0F));
            pose.scale(0.27F, 0.27F, 0.27F);
            drawItem.accept(index);
            pose.popPose();
        }
    }
}
