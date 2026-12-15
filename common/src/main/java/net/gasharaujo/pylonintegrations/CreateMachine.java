package net.gasharaujo.pylonintegrations;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public enum CreateMachine {
    SPOUT(1, "spout", "filling"),
    FAN(1, "encased_fan"),
    DEPLOYER(1, "deployer", "deploying", "item_application"),
    PRESS(Integer.MAX_VALUE, "mechanical_press", "pressing"),
    COMPACTING(Integer.MAX_VALUE, "", "compacting"),
    MIXER(Integer.MAX_VALUE, "mechanical_mixer", "mixing"),
    CRUSHING_WHEEL(0, "crushing_wheel", "crushing", "milling"),
    MILLSTONE(0, "millstone", "milling"),
    SANDPAPER(0, "sand_paper", "sandpaper_polishing"),
    SAW(0, "mechanical_saw", "cutting");

    private final int auxiliaries;
    private final String item;
    private final List<String> recipes;

    CreateMachine(int auxiliaries, String item, String... recipes) {
        this.auxiliaries = auxiliaries;
        this.item = item;
        this.recipes = List.of(recipes);
    }

    public String configName() { return name().toLowerCase(Locale.ROOT); }
    public int auxiliaries() { return auxiliaries; }
    public List<String> recipes() { return recipes; }
    public boolean enabled() {
        return Platform.loaded("create") && IntegrationConfig.enabled("create") &&
            IntegrationConfig.enabled("create." + configName()) &&
            (this != COMPACTING || IntegrationConfig.enabled("create.press"));
    }

    String addonId() {
        return "gash_super_pylons_integrations:create/" + name().toLowerCase(java.util.Locale.ROOT);
    }

    static CreateMachine fromAddon(String id) {
        for (CreateMachine machine : values()) if (machine.addonId().equals(id)) return machine;
        return null;
    }

    public static CreateMachine of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("create")) return null;
        return switch (id.getPath()) {
            case "red_sand_paper" -> SANDPAPER;
            default -> {
                CreateMachine result = null;
                for (CreateMachine machine : values()) {
                    if (machine.item.equals(id.getPath())) {
                        result = machine;
                        break;
                    }
                }
                yield result;
            }
        };
    }
}
