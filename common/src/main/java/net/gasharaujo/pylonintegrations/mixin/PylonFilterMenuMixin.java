package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.CreateProcessing;
import net.gasharaujo.pylonintegrations.FilterTabs;
import net.gasharaujo.pylonintegrations.OutputFilter;
import net.gasharaujo.pylonintegrations.PylonIntegrationAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonFilterMenuBase;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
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
@Mixin(value = PylonFilterMenuBase.class, remap = false)
abstract class PylonFilterMenuMixin extends AbstractContainerMenu implements FilterTabs {
    @Shadow @Final private PylonBlockEntityBase pylon;
    @Shadow public abstract java.util.List<String> availableTags(int slot);
    @Unique private boolean gspi$output;
    @Unique private DataSlot gspi$flags;
    @Unique private DataSlot gspi$tagsLow;
    @Unique private DataSlot gspi$tagsHigh;

    protected PylonFilterMenuMixin() { super(null, 0); }

    @Redirect(method = "<init>", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/gasharaujo/superpylons/block/PylonBlockEntityBase;filter:Lnet/minecraft/world/SimpleContainer;"))
    private SimpleContainer gspi$tabSlots(PylonBlockEntityBase owner) {
        var access = PylonIntegrationAccess.of(owner);
        return new GhostSlots(() -> gspi$serverOutput() ? gspi$filter().items() : access.integrationInputFilter());
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void gspi$initTabs(int id, Inventory inventory, PylonBlockEntityBase owner, CallbackInfo callback) {
        gspi$flags = addDataSlot(owner == null ? DataSlot.standalone() : FilterTabs.serverData(this::gspi$serverFlags));
        gspi$tagsLow = addDataSlot(owner == null ? DataSlot.standalone() : FilterTabs.serverData(() -> gspi$tagBits(0)));
        gspi$tagsHigh = addDataSlot(owner == null ? DataSlot.standalone() : FilterTabs.serverData(() -> gspi$tagBits(14)));
    }

    @Unique
    private int gspi$serverFlags() {
        if (!CreateProcessing.hasOutputFilter(pylon)) return 0;
        if (!gspi$output) return AVAILABLE;
        return AVAILABLE | OUTPUT_SELECTED | (gspi$filter().allowList() ? ALLOW_OUTPUT : 0);
    }

    @Unique
    private boolean gspi$serverOutput() {
        return pylon != null && gspi$output && CreateProcessing.hasOutputFilter(pylon);
    }

    @Unique
    private OutputFilter gspi$filter() {
        return PylonIntegrationAccess.of(pylon).integrations().outputFilter(pylon.getLevel());
    }

    @Unique
    private int gspi$tagBits(int start) {
        if (!gspi$serverOutput()) return 0;
        int bits = 0;
        for (int slot = start; slot < Math.min(start + 14, OutputFilter.SIZE); slot++) {
            if (gspi$filter().tag(slot) != null) bits |= 1 << (slot - start);
        }
        return bits;
    }

    @Override public boolean hasOutputTab() { return gspi$flags != null && (gspi$flags.get() & AVAILABLE) != 0; }
    @Override public boolean viewingOutput() { return hasOutputTab() && (gspi$flags.get() & OUTPUT_SELECTED) != 0; }

    @Inject(method = "isAllowList", at = @At("HEAD"), cancellable = true)
    private void gspi$outputMode(CallbackInfoReturnable<Boolean> callback) {
        if (viewingOutput()) callback.setReturnValue((gspi$flags.get() & ALLOW_OUTPUT) != 0);
    }

    @Inject(method = "isTagSelected", at = @At("HEAD"), cancellable = true)
    private void gspi$outputTag(int slot, CallbackInfoReturnable<Boolean> callback) {
        if (!viewingOutput() || slot < 0 || slot >= OutputFilter.SIZE) return;
        int bits = slot < 14 ? gspi$tagsLow.get() : gspi$tagsHigh.get();
        callback.setReturnValue((bits & 1 << (slot % 14)) != 0);
    }

    @Inject(method = "setGhostItem", at = @At("HEAD"), cancellable = true)
    private void gspi$setOutputItem(Player player, int slot, ItemStack item, CallbackInfo callback) {
        if (!gspi$serverOutput()) return;
        callback.cancel();
        if (slot < 0 || slot >= OutputFilter.SIZE || !stillValid(player)) return;
        var filter = gspi$filter();
        filter.items().setItem(slot, item.copyWithCount(1));
        filter.setTag(slot, null);
        pylon.setChanged();
    }

    @Inject(method = "setGhostTag", at = @At("HEAD"), cancellable = true)
    private void gspi$setOutputTag(Player player, int slot, String tag, CallbackInfo callback) {
        if (!gspi$serverOutput()) return;
        callback.cancel();
        if (slot < 0 || slot >= OutputFilter.SIZE || !stillValid(player)) return;
        if (tag.isEmpty() || availableTags(slot).contains(tag)) {
            gspi$filter().setTag(slot, tag.isEmpty() ? null : tag);
            pylon.setChanged();
        }
    }

    @Inject(method = {"clickMenuButton", "m_6366_"}, at = @At("HEAD"), cancellable = true)
    private void gspi$tabButton(Player player, int button, CallbackInfoReturnable<Boolean> callback) {
        if (pylon == null || !stillValid(player) || !hasOutputTab()) return;
        if (button == INPUT_BUTTON || button == OUTPUT_BUTTON) {
            gspi$output = button == OUTPUT_BUTTON;
        } else if (button == 0 && gspi$serverOutput()) {
            gspi$filter().toggleMode();
            pylon.setChanged();
        } else {
            return;
        }
        broadcastChanges();
        callback.setReturnValue(true);
    }
}
