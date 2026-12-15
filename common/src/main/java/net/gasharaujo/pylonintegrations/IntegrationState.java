package net.gasharaujo.pylonintegrations;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.gasharaujo.superpylons.block.PylonWire;
import net.gasharaujo.superpylons.block.PylonUpgradeData;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class IntegrationState {
    private static final String PREFIX = "gspi=";
    private String machineData = "";
    private String definitionId = "";
    private ItemStack machine;
    private CreateMachine kind;
    private BotaniaMachine botania;
    int manaRemainder;
    Object manaReceiver;
    boolean manaPublished;
    private String outputFilterData = "";
    private OutputFilter outputFilter;
    public Link owner;
    public final Set<Link> auxiliaries = new LinkedHashSet<>();
    public final Set<PedestalWire> pedestalWires = new LinkedHashSet<>();
    public final List<String> pendingFluids = new ArrayList<>();
    public boolean pendingItems;

    public record PedestalWire(Link pedestal, PylonWire.Type type, boolean incoming) {
        String encode() {
            return (incoming ? "in" : type.name()) + ":" + pedestal.encode();
        }

        static PedestalWire decode(String entry) {
            int separator = entry.indexOf(':');
            if (separator < 0) return null;
            Link pedestal = Link.decode(entry.substring(separator + 1));
            if (pedestal == null) return null;
            String type = entry.substring(0, separator);
            if (type.equals("in")) return new PedestalWire(pedestal, null, true);
            try {
                return new PedestalWire(pedestal, PylonWire.Type.valueOf(type), false);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    public ItemStack machine(Level level) {
        if (machine == null && level != null) machine = Platform.readItem(level, machineData);
        return machine == null ? ItemStack.EMPTY : machine;
    }

    public boolean installed() {
        return !machineData.isEmpty() || machine != null && !machine.isEmpty();
    }

    public void setMachine(ItemStack stack) {
        machine = stack;
        machineData = "";
        if (stack.isEmpty()) {
            definitionId = "";
            kind = null;
            botania = null;
        }
    }

    public void install(ItemStack stack, PylonUpgradeData.Definition definition) {
        setMachine(stack);
        definitionId = definition.id();
        kind = CreateMachine.fromAddon(definition.addon());
        botania = BotaniaMachine.fromAddon(definition.addon());
    }

    PylonUpgradeData.Definition definition(Level level) {
        ItemStack stack = machine(level);
        if (stack.isEmpty()) return null;
        var definition = definitionId.isEmpty() ? PylonUpgradeData.forItem(level, stack) :
            PylonUpgradeData.definition(level, definitionId);
        if (definition == null || definition.slot() != PylonUpgrade.Slot.PROCESSING ||
            !definition.item().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) return null;
        String addon = kind != null ? kind.addonId() : botania != null ? botania.addonId() : "";
        return definition.addon().equals(addon) ? definition : null;
    }

    public CreateMachine kind() { return kind; }
    public BotaniaMachine botania() { return botania; }

    int auxiliaryLimit() {
        if (kind != null && kind.enabled()) {
            return kind == CreateMachine.PRESS && !CreateMachine.COMPACTING.enabled() ? 0 : kind.auxiliaries();
        }
        return botania != null && botania.enabled() ? botania.auxiliaries : -1;
    }

    public OutputFilter outputFilter(Level level) {
        if (outputFilter == null) {
            outputFilter = new OutputFilter();
            outputFilter.load(level, outputFilterData);
        }
        return outputFilter;
    }

    public void clearOutputFilter() {
        outputFilter = null;
        outputFilterData = "";
    }

    public String appendTo(String upgrades, Level level) {
        var fields = new ArrayList<String>();
        if (machine != null && level != null && !machine.isEmpty()) machineData = Platform.writeItem(level, machine);
        if (!machineData.isEmpty()) fields.add("m:" + escape(machineData));
        if (!definitionId.isEmpty()) fields.add("d:" + definitionId);
        if (kind != null) fields.add("k:" + kind.name());
        if (botania != null) fields.add("b:" + botania.name());
        if (manaRemainder > 0) fields.add("u:" + manaRemainder);
        if (owner != null) fields.add("o:" + owner.encode());
        for (Link entry : auxiliaries) fields.add("a:" + entry.encode());
        for (PedestalWire entry : pedestalWires) fields.add("w:" + entry.encode());
        for (String fluid : pendingFluids) fields.add("f:" + escape(fluid));
        if (pendingItems) fields.add("i:1");
        if (outputFilter != null && level != null) outputFilterData = outputFilter.save(level);
        if (!outputFilterData.isEmpty()) fields.add("x:" + escape(outputFilterData));
        if (fields.isEmpty()) return upgrades;
        return (upgrades.isEmpty() ? "" : upgrades + ",") + PREFIX + String.join(";", fields);
    }

    public void load(String upgrades) {
        machineData = "";
        definitionId = "";
        machine = null;
        kind = null;
        botania = null;
        manaRemainder = 0;
        owner = null;
        auxiliaries.clear();
        pedestalWires.clear();
        pendingFluids.clear();
        pendingItems = false;
        clearOutputFilter();
        for (String upgrade : upgrades.split(",")) {
            if (!upgrade.startsWith(PREFIX)) continue;
            for (String entry : upgrade.substring(PREFIX.length()).split(";")) readField(entry);
        }
    }

    private void readField(String entry) {
        if (entry.length() < 3 || entry.charAt(1) != ':') return;
        String value = entry.substring(2);
        switch (entry.charAt(0)) {
            case 'm' -> machineData = unescape(value);
            case 'd' -> definitionId = value;
            case 'k' -> {
                try {
                    kind = CreateMachine.valueOf(value);
                } catch (IllegalArgumentException ignored) {
                    kind = null;
                }
            }
            case 'o' -> owner = Link.decode(value);
            case 'b' -> {
                try { botania = BotaniaMachine.valueOf(value); } catch (IllegalArgumentException ignored) { }
            }
            case 'u' -> {
                try { manaRemainder = Math.max(0, Math.min(BotaniaMana.MANA_PER_MB - 1, Integer.parseInt(value))); }
                catch (NumberFormatException ignored) { }
            }
            case 'a' -> {
                Link link = Link.decode(value);
                if (link != null) auxiliaries.add(link);
            }
            case 'w' -> {
                PedestalWire wire = PedestalWire.decode(value);
                if (wire != null) pedestalWires.add(wire);
            }
            case 'f' -> {
                String fluid = unescape(value);
                if (!fluid.isEmpty()) pendingFluids.add(fluid);
            }
            case 'i' -> pendingItems = value.equals("1");
            case 'x' -> outputFilterData = unescape(value);
            default -> { }
        }
    }

    static String escape(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    static String unescape(String value) {
        try {
            return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }
}
