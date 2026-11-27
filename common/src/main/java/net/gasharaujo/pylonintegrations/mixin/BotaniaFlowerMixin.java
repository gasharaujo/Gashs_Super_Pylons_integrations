package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.BotaniaMana;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
    "vazkii.botania.api.block_entity.BindableSpecialFlowerBlockEntity",
    "velrondevs.botania.api.block_entity.BindableSpecialFlowerBlockEntity"
}, remap = false)
abstract class BotaniaFlowerMixin {
    @Shadow @Final private Class<?> bindClass;
    @Shadow public abstract BlockPos getBindingPos();

    @Unique
    private PylonBlockEntityBase gspi$pylonAt(BlockPos pos) {
        var level = ((BlockEntity) (Object) this).getLevel();
        return pos != null && level != null && level.hasChunkAt(pos)
            && level.getBlockEntity(pos) instanceof PylonBlockEntityBase pylon ? pylon : null;
    }

    @Inject(method = "findBindCandidateAt", at = @At("HEAD"), cancellable = true)
    private void gspi$unwrapPylon(BlockPos pos, CallbackInfoReturnable<Object> callback) {
        var pylon = gspi$pylonAt(pos);
        if (pylon == null) return;
        var receiver = BotaniaMana.receiver(pylon);
        if (bindClass.isInstance(receiver)) callback.setReturnValue(receiver);
    }

    @Inject(method = "getHudIcon", at = @At("HEAD"), cancellable = true)
    private void gspi$usePylonIcon(CallbackInfoReturnable<ItemStack> callback) {
        var pylon = gspi$pylonAt(getBindingPos());
        if (pylon != null && bindClass.isInstance(BotaniaMana.receiver(pylon))) {
            // The mana receiver is a proxy. Botania's HUD expects a block entity for its icon.
            callback.setReturnValue(new ItemStack(pylon.getBlockState().getBlock()));
        }
    }
}
