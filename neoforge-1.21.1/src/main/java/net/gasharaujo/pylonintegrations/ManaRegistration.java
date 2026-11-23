package net.gasharaujo.pylonintegrations;

import net.gasharaujo.superpylons.SuperPylonsMod;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class ManaRegistration {
    private static final DeferredRegister<FluidType> TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, IntegrationConfig.ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, IntegrationConfig.ID);
    static final DeferredHolder<FluidType, FluidType> TYPE =
        TYPES.register(LiquidMana.NAME, () -> new FluidType(FluidType.Properties.create()));
    static final DeferredHolder<Fluid, Fluid> FLUID = FLUIDS.register(LiquidMana.NAME, () -> new LiquidMana() {
        @Override public FluidType getFluidType() { return TYPE.get(); }
    });

    private ManaRegistration() {}

    static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
        if (Platform.loaded("gash_super_pylons") && BotaniaApi.enabled()) PylonSupport.register(bus);
    }

    @SuppressWarnings("unchecked")
    static BlockCapability<Object, Direction> receiverCapability() {
        return (BlockCapability<Object, Direction>) BotaniaApi.field("api.BotaniaCapabilities", "MANA_RECEIVER");
    }

    private static final class PylonSupport {
        private static void register(IEventBus bus) {
            bus.addListener(PylonSupport::registerMana);
        }

        private static void registerMana(RegisterCapabilitiesEvent event) {
            event.registerBlockEntity(receiverCapability(), SuperPylonsMod.SUPER_PYLON_ENTITY.get(),
                (pylon, side) -> BotaniaMana.receiver(pylon));
        }
    }
}
