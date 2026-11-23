package net.gasharaujo.pylonintegrations;

import java.util.function.Consumer;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class ManaRegistration {
    private static final DeferredRegister<FluidType> TYPES =
        DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, IntegrationConfig.ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, IntegrationConfig.ID);
    private static final RegistryObject<FluidType> TYPE = TYPES.register(LiquidMana.NAME,
        () -> new FluidType(FluidType.Properties.create()) {
            @Override
            public void initializeClient(Consumer<IClientFluidTypeExtensions> extensions) {
                extensions.accept(new IClientFluidTypeExtensions() {
                    @Override public ResourceLocation getStillTexture() { return new ResourceLocation("minecraft", "block/water_still"); }
                    @Override public ResourceLocation getFlowingTexture() { return new ResourceLocation("minecraft", "block/water_flow"); }
                    @Override public int getTintColor() { return 0xFF57CDEB; }
                });
            }
        });
    static final RegistryObject<Fluid> FLUID = FLUIDS.register(LiquidMana.NAME, () -> new LiquidMana() {
        @Override public FluidType getFluidType() { return TYPE.get(); }
    });

    private ManaRegistration() {}

    static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
        if (Platform.loaded("gash_super_pylons") && BotaniaApi.enabled()) {
            MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, ManaRegistration::attach);
        }
    }

    @SuppressWarnings("unchecked")
    static Capability<Object> receiverCapability() {
        return (Capability<Object>) BotaniaApi.field("api.BotaniaForgeCapabilities", "MANA_RECEIVER");
    }

    private static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof PylonBlockEntityBase pylon)) return;
        LazyOptional<Object> receiver = LazyOptional.of(() -> BotaniaMana.receiver(pylon));
        event.addCapability(new ResourceLocation(IntegrationConfig.ID, "mana_receiver"), new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> requested, Direction side) {
                return requested == receiverCapability() && !pylon.isRemoved() && BotaniaMana.tank(pylon)
                    ? receiver.cast() : LazyOptional.empty();
            }
        });
        event.addListener(receiver::invalidate);
    }
}
