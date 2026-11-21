package net.gasharaujo.pylonintegrations;

import java.util.UUID;
import net.minecraft.core.BlockPos;

public record Link(BlockPos position, UUID identity) {
    public String encode() {
        return position.asLong() + ":" + identity;
    }

    public static Link decode(String value) {
        int separator = value.indexOf(':');
        if (separator < 0) return null;
        try {
            return new Link(BlockPos.of(Long.parseLong(value.substring(0, separator))),
                UUID.fromString(value.substring(separator + 1)));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
