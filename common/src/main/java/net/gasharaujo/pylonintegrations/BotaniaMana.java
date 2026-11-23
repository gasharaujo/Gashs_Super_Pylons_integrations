package net.gasharaujo.pylonintegrations;

import java.lang.reflect.Proxy;
import java.util.Optional;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public final class BotaniaMana {
    // A standard pool holds 1,000,000 mana, represented by 10 buckets in a pylon.
    static final int MANA_PER_MB = 100;

    private BotaniaMana() {}

    public static boolean tank(PylonBlockEntityBase pylon) {
        return pylon.getSpecialty() == PylonUpgrade.FLUID_STORAGE ||
            PylonIntegrationAccess.of(pylon).integrations().botania() != null;
    }

    public static boolean acceptsFluid(BotaniaMachine machine, Fluid fluid) {
        return isMana(fluid) || machine == BotaniaMachine.APOTHECARY && fluid == Fluids.WATER;
    }

    public static boolean isMana(Fluid fluid) { return fluid == ManaRegistration.FLUID.get(); }

    public static boolean hasRemainder(PylonBlockEntityBase pylon) {
        return PylonIntegrationAccess.of(pylon).integrations().manaRemainder != 0;
    }

    private static long scale(long milliBuckets) {
        return Math.min(Long.MAX_VALUE / MANA_PER_MB, milliBuckets) * MANA_PER_MB;
    }

    private static long capacity(PylonBlockEntityBase pylon) {
        long whole = pylon.getFluidCapacity();
        if (hasRemainder(pylon) && whole < Long.MAX_VALUE) whole++;
        return scale(whole);
    }

    public static long amount(PylonBlockEntityBase pylon) {
        var fluid = Platform.storedFluid(pylon);
        if (fluid != null && !isMana(fluid.fluid())) return 0;
        long volume = scale(pylon.getFluidAmount());
        int remainder = PylonIntegrationAccess.of(pylon).integrations().manaRemainder;
        return Math.min(Long.MAX_VALUE - remainder, volume) + remainder;
    }

    static long space(PylonBlockEntityBase pylon) {
        if (!tank(pylon) || pylon.isRemoved() || pylon.isVoid()) return 0;
        var stored = Platform.storedFluid(pylon);
        if (stored != null && !isMana(stored.fluid())) return 0;
        return Math.max(0, capacity(pylon) - amount(pylon));
    }

    static int change(PylonBlockEntityBase pylon, int requested) {
        if (!(pylon.getLevel() instanceof ServerLevel) || !tank(pylon)) return 0;
        long before = amount(pylon);
        long change = requested >= 0 ? Math.min(requested, space(pylon)) : -Math.min(-(long) requested, before);
        if (change == 0) return 0;
        if (change < 0 && pylon.isCreativeStorage()) return (int) change;
        long after = before + change;
        int volume = (int) (after / MANA_PER_MB - before / MANA_PER_MB);
        var access = PylonIntegrationAccess.of(pylon);
        var state = access.integrations();
        if (volume != 0) {
            int priorRemainder = state.manaRemainder;
            // Release the reserved mB while converting part of this exact mana balance to whole mB.
            state.manaRemainder = 0;
            try {
                if (Platform.moveManaFluid(pylon, Math.abs(volume), volume > 0, true) != Math.abs(volume) ||
                    Platform.moveManaFluid(pylon, Math.abs(volume), volume > 0, false) != Math.abs(volume)) return 0;
            } finally {
                state.manaRemainder = priorRemainder;
            }
        }
        state.manaRemainder = (int) (after % MANA_PER_MB);
        access.integrationSync();
        return (int) change;
    }

    public static long transfer(PylonBlockEntityBase source, PylonBlockEntityBase target, long limit) {
        int requested = (int) Math.min(Integer.MAX_VALUE, Math.min(scale(limit), Math.min(amount(source), space(target))));
        if (requested <= 0) return 0;
        int removed = -change(source, -requested);
        int inserted = change(target, removed);
        if (removed > inserted && !source.isCreativeStorage()) change(source, removed - inserted);
        return occupiedVolume(inserted);
    }

    // Return -1 when the normal fluid capability should handle the neighbour.
    public static long transferAdjacent(PylonBlockEntityBase pylon, ServerLevel level, BlockPos target, boolean importing, long limit) {
        if (!BotaniaApi.enabled() || !tank(pylon) || !level.hasChunkAt(target)) return -1;
        Direction side = null;
        for (Direction direction : Direction.values()) {
            if (target.relative(direction).equals(pylon.getBlockPos())) {
                side = direction;
                break;
            }
        }
        var other = Platform.manaReceiver(level, target, side);
        if (other == null) return -1;
        int current = BotaniaApi.number(BotaniaApi.call(other, "getCurrentMana"), 0);
        if (importing) {
            if (!BotaniaApi.type("api.mana.ManaPool").isInstance(other)) return -1;
            int received = change(pylon, (int) Math.min(current, Math.min(scale(limit), space(pylon))));
            if (received > 0) BotaniaApi.call(other, "receiveMana", -received);
            return occupiedVolume(received);
        }
        if (!Boolean.TRUE.equals(BotaniaApi.call(other, "canReceiveManaFromBursts"))) return 0;
        int request = (int) Math.min(Integer.MAX_VALUE, Math.min(amount(pylon), scale(limit)));
        if (request <= 0) return 0;
        int removed = -change(pylon, -request);
        if (removed <= 0) return 0;
        BotaniaApi.call(other, "receiveMana", removed);
        int inserted = Math.max(0, Math.min(removed, BotaniaApi.number(BotaniaApi.call(other, "getCurrentMana"), current) - current));
        if (inserted < removed && !pylon.isCreativeStorage()) change(pylon, removed - inserted);
        return occupiedVolume(inserted);
    }

    private static long occupiedVolume(int mana) { return ((long) mana + MANA_PER_MB - 1) / MANA_PER_MB; }

    public static Object receiver(PylonBlockEntityBase pylon) {
        if (!BotaniaApi.enabled() || pylon.isRemoved() || !tank(pylon)) return null;
        var state = PylonIntegrationAccess.of(pylon).integrations();
        if (state.manaReceiver == null) {
            var collector = BotaniaApi.type("api.mana.ManaCollector");
            var pool = BotaniaApi.type("api.mana.ManaPool");
            state.manaReceiver = Proxy.newProxyInstance(collector.getClassLoader(), new Class<?>[] {collector, pool},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getManaReceiverLevel" -> pylon.getLevel();
                    case "getManaReceiverPos" -> pylon.getBlockPos();
                    case "getCurrentMana" -> (int) Math.min(Integer.MAX_VALUE, amount(pylon));
                    case "getMaxMana" -> (int) Math.min(Integer.MAX_VALUE, capacity(pylon));
                    case "isFull" -> space(pylon) == 0;
                    case "receiveMana" -> { change(pylon, (Integer) args[0]); yield null; }
                    case "canReceiveManaFromBursts" -> space(pylon) > 0;
                    case "getManaYieldMultiplier" -> 1.0F;
                    case "isOutputtingPower" -> false;
                    case "getColor" -> Optional.empty();
                    case "onClientDisplayTick", "setColor" -> null;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Super Pylon mana receiver at " + pylon.getBlockPos();
                    default -> throw new UnsupportedOperationException(method.toString());
                });
        }
        return state.manaReceiver;
    }

    public static void update(PylonBlockEntityBase pylon) {
        var state = PylonIntegrationAccess.of(pylon).integrations();
        if (state.manaPublished && (pylon.isRemoved() || !tank(pylon))) detach(pylon);
        if (state.manaPublished || !BotaniaApi.enabled() || !tank(pylon)) return;
        var receiver = receiver(pylon);
        if (receiver != null) {
            BotaniaApi.network(receiver, true);
            state.manaPublished = true;
        }
    }

    public static void detach(PylonBlockEntityBase pylon) {
        var state = PylonIntegrationAccess.of(pylon).integrations();
        if (!state.manaPublished) return;
        BotaniaApi.network(state.manaReceiver, false);
        state.manaPublished = false;
    }
}
