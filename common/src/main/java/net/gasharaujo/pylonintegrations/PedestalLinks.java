package net.gasharaujo.pylonintegrations;

import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.UUID;
import net.gasharaujo.pylonintegrations.IntegrationState.PedestalWire;
import net.gasharaujo.pylonintegrations.mixin.PylonUpgradeMixin;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.PylonWire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class PedestalLinks {
    private static final String MOD = "ironpedestals";
    private static final String ANCHOR = "gash_super_pylons_integrations.pedestal";
    private static final String NATIVE_TOOL = "com.mowmaster.ironpedestals.Items.Tools.LinkingToolItem";

    private PedestalLinks() {}

    public static boolean enabled() {
        return Platform.loaded(MOD) && IntegrationConfig.enabled("iron_pedestals");
    }

    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!enabled() || player.isSpectator() || hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) return false;
        ItemStack tool = player.getItemInHand(hand);
        var id = BuiltInRegistries.ITEM.getKey(tool.getItem());
        BlockEntity target = level.getBlockEntity(pos);
        if (id.getNamespace().equals("gash_super_pylons") && isPedestal(target)) {
            for (PylonWire.Type type : PylonWire.Type.values()) {
                if (!type.id().equals(id.getPath()) || Platform.toolData(tool).isEmpty()) continue;
                if (level instanceof ServerLevel server) connectOutgoing(server, player, tool, target, type);
                return true;
            }
        }
        if (id.toString().equals("ironpedestals:tool_linkingtool") && target instanceof PylonBlockEntityBase pylon) {
            BlockPos selected = selectedPedestal(tool);
            if (selected == null || !level.hasChunkAt(selected) || !isPedestal(level.getBlockEntity(selected))) return false;
            if (level instanceof ServerLevel server) connectIncoming(server, player, tool, pylon, level.getBlockEntity(selected));
            return true;
        }
        return false;
    }

    private static void connectOutgoing(ServerLevel level, Player player, ItemStack wireItem, BlockEntity target,
                                        PylonWire.Type type) {
        String[] fields = Platform.toolData(wireItem).split("\\|", 3);
        Platform.clearToolData(wireItem);
        PylonBlockEntityBase pylon = CreateProcessing.selected(level, fields);
        if (pylon == null) {
            CreateProcessing.message(player, "wire_missing");
            return;
        }
        if (!within(pylon, target, PylonWire.MAX_LENGTH)) {
            CreateProcessing.message(player, "wire_distance");
            return;
        }
        var access = PylonIntegrationAccess.of(pylon);
        UUID id = identity(target, true);
        if (id == null) return;
        var anchor = new Link(target.getBlockPos(), id);
        var link = new PedestalWire(anchor, type, false);
        if (access.integrations().pedestalWires.remove(link)) {
            player.getInventory().placeItemBackInInventory(Platform.item("gash_super_pylons:" + type.id()));
            access.integrationSync();
            CreateProcessing.message(player, "wire_removed");
            return;
        }
        if (!access.integrationWireSupported(type, false) ||
            !Platform.canFill(level, target.getBlockPos(), pylon.workDirection().getOpposite(), type.name())) {
            CreateProcessing.message(player, "wire_incompatible");
            return;
        }
        access.integrations().pedestalWires.add(link);
        wireItem.shrink(1);
        access.integrationSync();
        CreateProcessing.message(player, "wire_connected");
    }

    private static void connectIncoming(ServerLevel level, Player player, ItemStack tool, PylonBlockEntityBase pylon,
                                        BlockEntity pedestal) {
        if (pylon.isHub() || !within(pylon, pedestal, pedestalRange(pedestal))) {
            CreateProcessing.message(player, "wire_distance");
            return;
        }
        var access = PylonIntegrationAccess.of(pylon);
        UUID id = identity(pedestal, true);
        if (id == null) return;
        var link = new PedestalWire(new Link(pedestal.getBlockPos(), id), null, true);
        if (access.integrations().pedestalWires.remove(link)) {
            CreateProcessing.message(player, "wire_removed");
        } else {
            access.integrations().pedestalWires.add(link);
            CreateProcessing.message(player, "wire_connected");
        }
        access.integrationSync();
        try {
            if (!Boolean.TRUE.equals(toolMethod("isSticky").invoke(null, tool))) toolMethod("clear").invoke(null, tool);
        } catch (ReflectiveOperationException ignored) {
            // Earlier tool builds may keep the selection until cleared by the player.
        }
    }

    private static boolean within(PylonBlockEntityBase pylon, BlockEntity other, int range) {
        return pylon.getBlockPos().distSqr(other.getBlockPos()) <= (double) range * range;
    }

    private static boolean isPedestal(BlockEntity entity) {
        return entity != null && !entity.isRemoved() &&
            BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(MOD);
    }

    private static UUID identity(BlockEntity pedestal, boolean initialize) {
        return Platform.pedestalIdentity(pedestal, ANCHOR, initialize);
    }

    private static Method toolMethod(String method) throws ReflectiveOperationException {
        return Class.forName(NATIVE_TOOL).getMethod(method, ItemStack.class);
    }

    private static BlockPos selectedPedestal(ItemStack tool) {
        try {
            if (Boolean.TRUE.equals(toolMethod("isReceiving").invoke(null, tool))) return null;
            return (BlockPos) toolMethod("getSelected").invoke(null, tool);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    private static int pedestalRange(BlockEntity pedestal) {
        try {
            return (int) pedestal.getClass().getMethod("getLinkingRange").invoke(pedestal);
        } catch (ReflectiveOperationException ignored) {
            return PylonWire.MAX_LENGTH;
        }
    }

    public static void tick(PylonBlockEntityBase pylon, ServerLevel level) {
        var access = PylonIntegrationAccess.of(pylon);
        var wires = access.integrations().pedestalWires;
        if (wires.isEmpty() || !enabled()) return;
        PylonUpgrade storage = CreateProcessing.upgrade(pylon, PylonUpgrade.Slot.STORAGE);
        int tier = storage == null ? 0 : storage.tier();
        long[] budgets = {
            pylon.getEnergyCapacity() / 10L,
            PylonUpgradeMixin.gspi$itemTransfer(tier, level.getGameTime(), pylon.getBlockPos().hashCode()),
            PylonUpgradeMixin.gspi$fluidTransfer(tier),
            pylon.getExperienceCapacity() / 10
        };
        boolean changed = false;
        for (Iterator<PedestalWire> links = wires.iterator(); links.hasNext();) {
            var wire = links.next();
            var pos = wire.pedestal().position();
            if (!level.hasChunkAt(pos)) continue;
            var target = level.getBlockEntity(pos);
            if (!isPedestal(target) || !wire.pedestal().identity().equals(identity(target, false))) {
                links.remove();
                dropWire(pylon, level, wire);
                changed = true;
                continue;
            }
            if (wire.incoming()) {
                if (!within(pylon, target, pedestalRange(target)) || powered(target)) continue;
                for (PylonWire.Type type : PylonWire.Type.values()) transfer(pylon, access, level, wire, budgets, type);
            } else {
                transfer(pylon, access, level, wire, budgets, wire.type());
            }
        }
        if (changed) access.integrationSync();
    }

    private static boolean powered(BlockEntity pedestal) {
        try {
            return Boolean.TRUE.equals(pedestal.getClass().getMethod("isPowered").invoke(pedestal));
        } catch (ReflectiveOperationException ignored) {
            return pedestal.getLevel() != null && pedestal.getLevel().hasNeighborSignal(pedestal.getBlockPos());
        }
    }

    private static void transfer(PylonBlockEntityBase pylon, PylonIntegrationAccess access, ServerLevel level,
                                 PedestalWire wire, long[] budgets, PylonWire.Type type) {
        boolean bulk = pylon.hasBulkTransfer();
        long amount = bulk ? Long.MAX_VALUE : budgets[type.ordinal()];
        if (amount <= 0 || !access.integrationWireSupported(type, wire.incoming())) return;
        var position = wire.pedestal().position();
        long moved = type == PylonWire.Type.XP ? Platform.movePedestalXp(pylon, level, position, wire.incoming(), amount) : -1;
        if (moved < 0) moved = access.integrationMoveExternal(level, position, type, wire.incoming(), amount);
        if (!bulk) budgets[type.ordinal()] = Math.max(0, amount - moved);
    }

    public static void dropWires(PylonBlockEntityBase pylon, ServerLevel level) {
        var links = PylonIntegrationAccess.of(pylon).integrations().pedestalWires;
        for (var wire : links) dropWire(pylon, level, wire);
        links.clear();
    }

    private static void dropWire(PylonBlockEntityBase pylon, ServerLevel level, PedestalWire link) {
        if (!link.incoming()) Block.popResource(level, pylon.getBlockPos(), Platform.item("gash_super_pylons:" + link.type().id()));
    }
}
