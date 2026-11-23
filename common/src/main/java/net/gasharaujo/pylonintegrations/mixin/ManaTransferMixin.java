package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.BotaniaMana;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonWire;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = SuperPylonBlockEntity.class, remap = false)
abstract class ManaTransferMixin {
    @Inject(method = "transferFluidTo", at = @At("HEAD"), cancellable = true)
    private void gspi$transferFraction(PylonBlockEntityBase target, long limit, CallbackInfoReturnable<Long> callback) {
        var source = (PylonBlockEntityBase) (Object) this;
        if (!BotaniaMana.hasRemainder(source) && !BotaniaMana.hasRemainder(target)) return;
        callback.setReturnValue(BotaniaMana.transfer(source, target, limit));
    }

    @Inject(method = "transferAdjacentExternal", at = @At("HEAD"), cancellable = true)
    private void gspi$transferMana(ServerLevel level, BlockPos target, PylonWire.Type type, boolean importing,
                                    long limit, CallbackInfoReturnable<Long> callback) {
        if (type != PylonWire.Type.FLUID) return;
        long moved = BotaniaMana.transferAdjacent((PylonBlockEntityBase) (Object) this, level, target, importing, limit);
        if (moved >= 0) callback.setReturnValue(moved);
    }
}
