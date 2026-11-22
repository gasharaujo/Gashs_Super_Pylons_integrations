package net.gasharaujo.pylonintegrations;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonWire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

public interface PylonIntegrationAccess {
    static PylonIntegrationAccess of(PylonBlockEntityBase pylon) {
        return (PylonIntegrationAccess) pylon;
    }

    IntegrationState integrations();
    SimpleContainer integrationInputFilter();
    UUID integrationIdentity();
    boolean integrationPaused();
    boolean integrationAllows(ItemStack item);
    long integrationExtract(ItemStack item, long amount, boolean simulate);
    void integrationRestore(ItemStack item);
    boolean integrationFuel(ServerLevel server, BlockPos source, BooleanSupplier consume);
    BiFunction<ItemStack, Boolean, ItemStack> integrationOutput(ServerLevel server);
    List<ItemStack> integrationOutputBuffer();
    void integrationFlush(BiFunction<ItemStack, Boolean, ItemStack> output);
    boolean integrationWireSupported(PylonWire.Type type, boolean input);
    long integrationMoveExternal(ServerLevel server, BlockPos other, PylonWire.Type type, boolean input, long limit);
    void integrationCapabilitiesChanged();
    void integrationSync();
}
