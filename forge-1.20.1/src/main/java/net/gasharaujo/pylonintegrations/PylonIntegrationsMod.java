package net.gasharaujo.pylonintegrations;

import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(IntegrationConfig.ID)
public final class PylonIntegrationsMod {
    public PylonIntegrationsMod() {
        IntegrationConfig.load(FMLPaths.CONFIGDIR.get());
        ManaRegistration.register(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
        if (ModList.get().isLoaded("gash_super_pylons") && ModList.get().isLoaded("ironpedestals")) {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(PylonIntegrationsMod::rightClick);
        }
    }

    private static void rightClick(RightClickBlock event) {
        if (PedestalLinks.use(event.getLevel(), event.getPos(), event.getEntity(), event.getHand())) {
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
            event.setCanceled(true);
        }
    }
}
