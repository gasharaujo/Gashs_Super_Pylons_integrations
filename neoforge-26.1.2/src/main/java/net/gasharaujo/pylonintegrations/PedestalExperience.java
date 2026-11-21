package net.gasharaujo.pylonintegrations;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class PedestalExperience {
    private static final String TYPE = "com.mowmaster.mowlib.transport.ExperienceTransportType";
    private static final Port PORT = discover();

    private record Port(BlockCapability<ResourceHandler<Resource>, Direction> capability, Resource experience) {}

    private PedestalExperience() {}

    @SuppressWarnings("unchecked")
    private static Port discover() {
        try {
            Class<?> type = Class.forName(TYPE);
            return new Port((BlockCapability<ResourceHandler<Resource>, Direction>) type.getField("BLOCK").get(null),
                (Resource) type.getField("EXPERIENCE").get(null));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    static boolean present(ServerLevel level, BlockPos pos, Direction side) {
        return PORT != null && level.getCapability(PORT.capability(), pos, side) != null;
    }

    static long move(PylonBlockEntityBase pylon, ServerLevel level, BlockPos pos, boolean importing, long limit) {
        if (PORT == null) return -1;
        var target = level.getCapability(PORT.capability(), pos, pylon.workDirection().getOpposite());
        if (target == null) return -1;
        int allowed = (int) Math.min(Integer.MAX_VALUE, importing
            ? pylon.receiveExperience(limit, true) : pylon.extractExperience(limit, true));
        if (allowed <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int moved = importing ? target.extract(PORT.experience(), allowed, tx) : target.insert(PORT.experience(), allowed, tx);
            if (moved == 0) return 0;
            long settled = importing ? pylon.receiveExperience(moved, false) : pylon.extractExperience(moved, false);
            if (settled != moved) {
                if (importing) pylon.extractExperience(settled, false);
                else pylon.receiveExperience(settled, false);
                return 0;
            }
            tx.commit();
            return moved;
        }
    }
}
