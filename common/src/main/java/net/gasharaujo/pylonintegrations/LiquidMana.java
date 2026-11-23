package net.gasharaujo.pylonintegrations;

import net.minecraft.world.level.material.EmptyFluid;
import net.minecraft.world.level.material.FluidState;

/** A fluid for tanks and transfer, without a world block or bucket. */
abstract class LiquidMana extends EmptyFluid {
    static final String NAME = "mana";

    @Override protected boolean isEmpty() { return false; }
    @Override public boolean isSource(FluidState state) { return true; }
    @Override public int getAmount(FluidState state) { return 8; }
}
