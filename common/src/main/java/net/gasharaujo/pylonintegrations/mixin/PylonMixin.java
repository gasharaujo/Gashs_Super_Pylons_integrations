package net.gasharaujo.pylonintegrations.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.gasharaujo.pylonintegrations.BotaniaMana;
import net.gasharaujo.pylonintegrations.CreateMachine;
import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.IntegrationState;
import net.gasharaujo.pylonintegrations.PedestalLinks;
import net.gasharaujo.pylonintegrations.PylonIntegrationAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.PylonUpgradeData;
import net.gasharaujo.superpylons.block.PylonUpgradeData.Definition;
import net.gasharaujo.superpylons.block.PylonWire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = PylonBlockEntityBase.class, remap = false)
abstract class PylonMixin implements PylonIntegrationAccess {
    @Shadow @Final protected List<ItemStack> outputBuffer;
    @Shadow @Final protected SimpleContainer filter;
    @Shadow private boolean contentsDropped;
    @Shadow abstract UUID wireId();
    @Shadow protected abstract void sync();
    @Shadow protected abstract void capabilitiesChanged();
    @Shadow protected abstract void returnTransferItems(ItemStack stack, boolean copied);
    @Shadow abstract long extractItemAmount(ItemStack stack, long quantity, boolean simulate);
    @Shadow protected abstract long transferAdjacentExternal(ServerLevel level, BlockPos pos, PylonWire.Type type,
        boolean importing, long limit);
    @Shadow private boolean automationPaused() { throw new AssertionError(); }
    @Shadow private boolean allowsItem(ItemStack stack) { throw new AssertionError(); }
    @Shadow private boolean supportsTransfer(PylonWire.Type type, boolean input) { throw new AssertionError(); }
    @Shadow private boolean consumeProcessingFuel(ServerLevel server, BlockPos source, BooleanSupplier input) { throw new AssertionError(); }
    @Shadow private BiFunction<ItemStack, Boolean, ItemStack> workOutput(ServerLevel server) { throw new AssertionError(); }
    @Shadow private void flushOutput(BiFunction<ItemStack, Boolean, ItemStack> output) { throw new AssertionError(); }

    @Unique private final IntegrationState gspi$state = new IntegrationState();
    @Unique private PylonBlockEntityBase gspi$self() { return (PylonBlockEntityBase) (Object) this; }

    @Override public IntegrationState integrations() { return gspi$state; }
    @Override public SimpleContainer integrationInputFilter() { return filter; }
    @Override public UUID integrationIdentity() { return wireId(); }
    @Override public boolean integrationPaused() { return automationPaused(); }
    @Override public boolean integrationAllows(ItemStack item) { return allowsItem(item); }
    @Override public long integrationExtract(ItemStack item, long amount, boolean simulate) {
        return extractItemAmount(item, amount, simulate);
    }
    @Override public void integrationRestore(ItemStack item) { returnTransferItems(item, false); }
    @Override public boolean integrationFuel(ServerLevel server, BlockPos source, BooleanSupplier consume) {
        return consumeProcessingFuel(server, source, consume);
    }
    @Override public BiFunction<ItemStack, Boolean, ItemStack> integrationOutput(ServerLevel server) { return workOutput(server); }
    @Override public List<ItemStack> integrationOutputBuffer() { return outputBuffer; }
    @Override public void integrationFlush(BiFunction<ItemStack, Boolean, ItemStack> output) { flushOutput(output); }
    @Override public boolean integrationWireSupported(PylonWire.Type type, boolean input) { return supportsTransfer(type, input); }
    @Override public long integrationMoveExternal(ServerLevel server, BlockPos other, PylonWire.Type type, boolean input, long limit) {
        return transferAdjacentExternal(server, other, type, input, limit);
    }
    @Override public void integrationCapabilitiesChanged() { capabilitiesChanged(); }
    @Override public void integrationSync() { sync(); }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void gspi$install(Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> callback) {
        if (CreateProcessing.install(gspi$self(), player, hand)) callback.setReturnValue(true);
    }

    @Inject(method = "tryRemoveUpgrade", at = @At("RETURN"), cancellable = true)
    private void gspi$remove(Player player, CallbackInfoReturnable<Boolean> callback) {
        var pylon = gspi$self();
        if (!pylon.hasFilter() && pylon.getLevel() instanceof ServerLevel) gspi$state.clearOutputFilter();
        if (!callback.getReturnValueZ() && CreateProcessing.remove(pylon, player)) callback.setReturnValue(true);
    }

    @Inject(method = "applyUpgradeSetup", at = @At("RETURN"))
    private void gspi$clearOmittedFilter(Player player, String setup, CallbackInfo callback) {
        if (!gspi$self().hasFilter()) gspi$state.clearOutputFilter();
    }

    @Inject(method = "install", at = @At("HEAD"), cancellable = true)
    private void gspi$protectProcessingSlot(Player player, ItemStack stack, Definition upgrade, CallbackInfo callback) {
        if (upgrade.slot() == PylonUpgrade.Slot.PROCESSING && (gspi$state.installed() ||
            CreateProcessing.isAuxiliary(gspi$self()) || CreateProcessing.isBotaniaAuxiliary(gspi$self()))) {
            CreateProcessing.message(player, "processing_occupied");
            callback.cancel();
        }
    }

    @Inject(method = "applyUpgradeSetup", at = @At("HEAD"), cancellable = true)
    private void gspi$protectSetup(Player player, String setup, CallbackInfo callback) {
        if (!gspi$state.installed() && !CreateProcessing.isAuxiliary(gspi$self()) && !CreateProcessing.isBotaniaAuxiliary(gspi$self())) return;
        for (String id : setup.split(",")) {
            var upgrade = PylonUpgradeData.setupDefinition(gspi$self().getLevel(), id);
            if (upgrade == null || upgrade.slot() != PylonUpgrade.Slot.PROCESSING) continue;
            CreateProcessing.message(player, "processing_occupied");
            callback.cancel();
            return;
        }
    }

    @Inject(method = "saveUpgrades", at = @At("RETURN"), cancellable = true)
    private void gspi$save(CallbackInfoReturnable<String> callback) {
        callback.setReturnValue(gspi$state.appendTo(callback.getReturnValue(), gspi$self().getLevel()));
    }

    @Inject(method = "loadUpgrades", at = @At("HEAD"))
    private void gspi$load(String saved, CallbackInfo callback) {
        gspi$state.load(saved);
    }

    @Unique
    private boolean gspi$isSpout() {
        return gspi$state.kind() == CreateMachine.SPOUT;
    }

    @Inject(method = "canStoreItem", at = @At("HEAD"), cancellable = true)
    private void gspi$spoutItems(ItemStack item, CallbackInfoReturnable<Boolean> callback) {
        if (gspi$isSpout() && CreateMachine.SPOUT.enabled()) callback.setReturnValue(false);
    }

    @Inject(method = "isTank", at = @At("HEAD"), cancellable = true)
    private void gspi$spoutTank(CallbackInfoReturnable<Boolean> callback) {
        if (gspi$isSpout() || gspi$state.botania() != null) callback.setReturnValue(true);
    }

    @Inject(method = "canFillFluid", at = @At("HEAD"), cancellable = true)
    private void gspi$spoutFluid(Fluid fluid, CallbackInfoReturnable<Boolean> callback) {
        if (BotaniaMana.hasRemainder(gspi$self()) && !BotaniaMana.isMana(fluid)) callback.setReturnValue(false);
        else if (gspi$state.botania() != null && BotaniaMana.acceptsFluid(gspi$state.botania(), fluid)) callback.setReturnValue(true);
        else if (gspi$isSpout() && fluid != Fluids.EMPTY) callback.setReturnValue(true);
    }

    @Inject(method = "getFluidCapacity", at = @At("RETURN"), cancellable = true)
    private void gspi$reserveManaRemainder(CallbackInfoReturnable<Long> callback) {
        long capacity = callback.getReturnValueJ();
        if (capacity > 0 && BotaniaMana.hasRemainder(gspi$self())) callback.setReturnValue(capacity - 1);
    }

    @Redirect(method = {"tryRemoveUpgrade", "applyUpgradeSetup"}, at = @At(value = "INVOKE",
        target = "Lnet/gasharaujo/superpylons/block/PylonBlockEntityBase;getFluidAmount()J"))
    private long gspi$occupiedFluid(PylonBlockEntityBase pylon) {
        long volume = pylon.getFluidAmount();
        return volume < Long.MAX_VALUE && BotaniaMana.hasRemainder(pylon) ? volume + 1 : volume;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void gspi$process(ServerLevel server, CallbackInfo callback) {
        var pylon = gspi$self();
        if (!pylon.isHub() && !pylon.isRemoved()) BotaniaMana.update(pylon);
        if (!gspi$state.installed() && !gspi$state.pendingItems && gspi$state.pendingFluids.isEmpty()) return;
        if (!pylon.isHub() && !pylon.isRemoved() && !automationPaused()) CreateProcessing.tick(pylon, server);
    }

    @Inject(method = "tickTransfers", at = @At("RETURN"))
    private void gspi$transfer(ServerLevel server, CallbackInfo callback) {
        PedestalLinks.tick(gspi$self(), server);
    }

    @Inject(method = "debugAuxiliaries", at = @At("RETURN"), cancellable = true)
    private void gspi$debugAuxiliaries(CallbackInfoReturnable<List<BlockPos>> callback) {
        if (gspi$state.auxiliaries.isEmpty()) return;
        var positions = new ArrayList<>(callback.getReturnValue());
        for (var auxiliary : gspi$state.auxiliaries) positions.add(auxiliary.position());
        callback.setReturnValue(List.copyOf(positions));
    }

    @Inject(method = "outgoingWires", at = @At("RETURN"), cancellable = true)
    private void gspi$renderExternalWires(CallbackInfoReturnable<List<PylonWire>> callback) {
        if (!PedestalLinks.enabled() || gspi$state.pedestalWires.isEmpty()) return;
        var wires = new ArrayList<>(callback.getReturnValue());
        for (var wire : gspi$state.pedestalWires) {
            if (!wire.incoming()) wires.add(new PylonWire(wire.type(), wire.pedestal().position(), wire.pedestal().identity()));
        }
        callback.setReturnValue(List.copyOf(wires));
    }

    @Inject(method = "dropContents", at = @At("HEAD"))
    private void gspi$drop(CallbackInfo callback) {
        var pylon = gspi$self();
        if (!(pylon.getLevel() instanceof ServerLevel server) || contentsDropped) return;
        PedestalLinks.dropWires(pylon, server);
        CreateProcessing.clearAuxiliaries(pylon);
        if (gspi$state.installed() && !pylon.hasPackedDrop()) {
            Block.popResource(server, pylon.getBlockPos(), gspi$state.machine(server));
            gspi$state.setMachine(ItemStack.EMPTY);
        }
    }

    @Inject(method = "hasPackedDrop", at = @At("HEAD"), cancellable = true)
    private void gspi$keepFluidResults(CallbackInfoReturnable<Boolean> callback) {
        if (!gspi$state.pendingFluids.isEmpty() || BotaniaMana.hasRemainder(gspi$self())) callback.setReturnValue(true);
    }
}
