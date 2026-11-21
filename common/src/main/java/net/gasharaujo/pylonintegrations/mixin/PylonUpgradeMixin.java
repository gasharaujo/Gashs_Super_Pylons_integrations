package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.superpylons.block.PylonUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(value = PylonUpgrade.class, remap = false)
public interface PylonUpgradeMixin {
    @Invoker("itemTransfer")
    static long gspi$itemTransfer(int tier, long tick, int phase) { throw new AssertionError(); }

    @Invoker("fluidTransfer")
    static long gspi$fluidTransfer(int tier) { throw new AssertionError(); }
}
