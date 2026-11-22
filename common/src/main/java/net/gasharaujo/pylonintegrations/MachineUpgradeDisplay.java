package net.gasharaujo.pylonintegrations;

import java.util.AbstractList;
import java.util.List;
import net.gasharaujo.superpylons.block.PylonUpgrade;

/** Adds the Processing slot to the renderer's list when the machine is owned by the addon. */
public final class MachineUpgradeDisplay extends AbstractList<PylonUpgrade> {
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

    @Override
    public PylonUpgrade get(int index) {
        if (index == slot) return PylonUpgrade.PULVERIZE;
        return nativeUpgrades.get(index > slot ? index - 1 : index);
    }

    @Override
    public int size() { return nativeUpgrades.size() + 1; }
}
