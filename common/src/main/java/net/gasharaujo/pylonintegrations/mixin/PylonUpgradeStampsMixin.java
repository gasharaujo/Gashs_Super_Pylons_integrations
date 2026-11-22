package net.gasharaujo.pylonintegrations.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.gasharaujo.pylonintegrations.MachineUpgradeDisplay;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.gasharaujo.superpylons.client.PylonUpgradeStamps", remap = false)
abstract class PylonUpgradeStampsMixin {
    @Shadow
    static List<?> stamps(List<PylonUpgrade> upgrades, ItemStack furnace,
                          Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model) {
        throw new AssertionError();
    }

    @Inject(method = "stamps", at = @At("RETURN"), cancellable = true)
    private static void gspi$machineStamp(List<PylonUpgrade> upgrades, ItemStack furnace,
                                          Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model,
                                          CallbackInfoReturnable<List<?>> callback) {
        if (!(upgrades instanceof MachineUpgradeDisplay display)) return;
        // Grindstone uses the base renderer's item-model stamp, including the normal slot layout.
        Object machineStamp = stamps(List.of(PylonUpgrade.GRINDSTONE), ItemStack.EMPTY, lookup,
            ignored -> display.model()).get(0);
        var result = new ArrayList<Object>(callback.getReturnValue());
        result.set(display.slot(), machineStamp);
        callback.setReturnValue(result);
    }
}
