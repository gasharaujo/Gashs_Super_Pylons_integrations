package net.gasharaujo.pylonintegrations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.AbstractList;
import java.util.List;
import net.gasharaujo.superpylons.block.PylonUpgrade;

/** Adds the Processing slot to the renderer's list when the machine is owned by the addon. */
public final class MachineUpgradeDisplay extends AbstractList<PylonUpgrade> {
    private static final float CRUSHING_WHEEL_SCALE = 0.60F;
    private static final boolean MODEL_STAMPS = supportsModelStamps();
    private final List<PylonUpgrade> nativeUpgrades;
    private final int slot;
    private final Object model;

    public MachineUpgradeDisplay(List<PylonUpgrade> nativeUpgrades, Object model) {
        this.nativeUpgrades = nativeUpgrades;
        this.model = model;
        int index = 0;
        while (index < nativeUpgrades.size() &&
            nativeUpgrades.get(index).slot().ordinal() < PylonUpgrade.Slot.PROCESSING.ordinal()) {
            index++;
        }
        slot = index;
    }

    public int slot() { return slot; }
    public Object model() { return model; }

    public static boolean modelStamps() { return MODEL_STAMPS; }

    private static boolean supportsModelStamps() {
        try {
            Class.forName("net.gasharaujo.superpylons.client.PylonUpgradeStamps$Stamp", false,
                MachineUpgradeDisplay.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static void orientCrushingWheel(PoseStack pose) {
        Platform.rotate(pose, Axis.XP.rotationDegrees(90));
        pose.scale(CRUSHING_WHEEL_SCALE, CRUSHING_WHEEL_SCALE, CRUSHING_WHEEL_SCALE);
    }

    @Override
    public PylonUpgrade get(int index) {
        if (index == slot) return PylonUpgrade.PULVERIZE;
        return nativeUpgrades.get(index > slot ? index - 1 : index);
    }

    @Override
    public int size() { return nativeUpgrades.size() + 1; }
}
