package net.gasharaujo.pylonintegrations;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public enum BotaniaMachine {
    POOL("mana_pool", "mana_infusion", 1),
    ALTAR("runic_altar", "runic_altar", Integer.MAX_VALUE),
    GATEWAY("alfheim_portal", "elven_trade", Integer.MAX_VALUE),
    PLATE("terra_plate", "terra_plate", Integer.MAX_VALUE),
    APOTHECARY("apothecary_default", "petal_apothecary", Integer.MAX_VALUE);

    private final String block;
    final String recipe;
    final int auxiliaries;

    BotaniaMachine(String block, String recipe, int auxiliaries) {
        this.block = block;
        this.recipe = "botania:" + recipe;
        this.auxiliaries = auxiliaries;
    }

    String configKey() { return "botania." + block; }
    boolean enabled() { return BotaniaApi.enabled() && IntegrationConfig.enabled(configKey()); }

    String addonId() {
        return "gash_super_pylons_integrations:botania/" + name().toLowerCase(java.util.Locale.ROOT);
    }

    static BotaniaMachine fromAddon(String id) {
        for (BotaniaMachine machine : values()) if (machine.addonId().equals(id)) return machine;
        return null;
    }

    static BotaniaMachine of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("botania")) return null;
        if (id.getPath().startsWith("apothecary_")) return APOTHECARY;
        for (BotaniaMachine machine : values()) {
            if (id.getPath().equals(machine.block)) return machine;
        }
        return null;
    }
}
