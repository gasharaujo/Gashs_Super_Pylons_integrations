package net.gasharaujo.pylonintegrations;

import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public interface FilterTabs {
    int INPUT_BUTTON = 1;
    int OUTPUT_BUTTON = 2;
    int AVAILABLE = 1;
    int OUTPUT_SELECTED = 2;
    int ALLOW_OUTPUT = 4;

    boolean hasOutputTab();
    boolean viewingOutput();

    static DataSlot serverData(IntSupplier value) {
        return new DataSlot() {
            @Override public int get() { return value.getAsInt(); }
            @Override public void set(int value) {}
        };
    }

    final class GhostSlots extends SimpleContainer {
        private final Supplier<SimpleContainer> current;

        public GhostSlots(Supplier<SimpleContainer> current) {
            super(OutputFilter.SIZE);
            this.current = current;
        }

        @Override public ItemStack getItem(int slot) { return current.get().getItem(slot); }
        @Override public void setItem(int slot, ItemStack stack) { current.get().setItem(slot, stack); }
        @Override public void setChanged() { if (current != null) current.get().setChanged(); }
    }
}
