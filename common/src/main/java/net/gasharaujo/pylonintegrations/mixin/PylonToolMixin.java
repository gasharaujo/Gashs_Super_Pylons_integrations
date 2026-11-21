package net.gasharaujo.pylonintegrations.mixin;

import java.util.function.Consumer;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonToolActions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = PylonToolActions.class, remap = false)
abstract class PylonToolMixin {
    @Inject(method = "useWrench", at = @At("HEAD"), cancellable = true)
    private static void gspi$bind(PylonBlockEntityBase pylon, Player player, ServerLevel level,
                                  String saved, Consumer<String> save, CallbackInfo callback) {
        if (CreateProcessing.bind(pylon, player, level, saved, save)) callback.cancel();
    }
}
