package net.gasharaujo.pylonintegrations;

import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

@Mod(IntegrationConfig.ID)
public final class PylonIntegrationsMod {
    public PylonIntegrationsMod(net.neoforged.bus.api.IEventBus bus) {
        IntegrationConfig.load(FMLPaths.CONFIGDIR.get());
        ManaRegistration.register(bus);
        if (ModList.get().isLoaded("gash_super_pylons") && ModList.get().isLoaded("ironpedestals")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PylonIntegrationsMod::rightClick);
        }
    }

    private static void rightClick(RightClickBlock event) {
        if (PedestalLinks.use(event.getLevel(), event.getPos(), event.getEntity(), event.getHand())) {
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
            event.setCanceled(true);
        }
    }
}
