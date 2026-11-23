package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.BotaniaMana;
import net.gasharaujo.pylonintegrations.PylonIntegrationAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockEntity.class, remap = false)
abstract class ManaLifecycleMixin {
    @Inject(method = {"setRemoved", "m_7651_"}, at = @At("HEAD"))
    private void gspi$removeManaNetwork(CallbackInfo callback) {
        if (this instanceof PylonIntegrationAccess) BotaniaMana.detach((PylonBlockEntityBase) (Object) this);
    }
}
