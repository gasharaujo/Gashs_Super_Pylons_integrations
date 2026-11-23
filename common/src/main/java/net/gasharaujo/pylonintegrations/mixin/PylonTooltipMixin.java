package net.gasharaujo.pylonintegrations.mixin;

import java.util.function.Consumer;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.PylonIntegrationAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.gasharaujo.superpylons.compat.PylonTooltip", remap = false)
abstract class PylonTooltipMixin {
    @Inject(method = "append", at = @At("RETURN"))
    private static void gspi$appendMachine(PylonBlockEntityBase pylon, Consumer<Component> lines, CallbackInfo callback) {
        var machine = CreateProcessing.installedMachine(pylon);
        if (machine.isEmpty()) return;
        if (pylon.getInstalledUpgrades().isEmpty()) {
            lines.accept(Component.translatable("tooltip.gash_super_pylons.upgrades"));
        }
        lines.accept(Component.translatable("tooltip.gash_super_pylons_integrations.processing",
            machine.getHoverName()).withStyle(ChatFormatting.BLUE));
        if (PylonIntegrationAccess.of(pylon).integrations().botania() != null) return;
        double uses = pylon.getFuelUses();
        String amount = uses % 1 == 0 ? Long.toString((long) uses) : Double.toString(uses);
        lines.accept(Component.translatable("tooltip.gash_super_pylons.fuel_uses", amount));
    }
}
