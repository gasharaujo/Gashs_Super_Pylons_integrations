package net.gasharaujo.pylonintegrations;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;

@EventBusSubscriber(modid = IntegrationConfig.ID, value = Dist.CLIENT)
public final class ManaClient {
    private ManaClient() {}

    @SubscribeEvent
    public static void register(RegisterFluidModelsEvent event) {
        Material still = new Material(Identifier.withDefaultNamespace("block/water_still"));
        Material flowing = new Material(Identifier.withDefaultNamespace("block/water_flow"));
        event.register(new FluidModel.Unbaked(still, flowing, null, FluidTintSources.constant(0xFF57CDEB)), ManaRegistration.FLUID);
    }
}
