package net.gasharaujo.pylonintegrations;

import java.util.StringJoiner;
import net.gasharaujo.superpylons.block.PylonItemRules;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class OutputFilter {
    public static final int SIZE = 27;
    private final SimpleContainer items = new SimpleContainer(SIZE);
    private final String[] tags = new String[SIZE];
    private boolean allowList;

    public SimpleContainer items() { return items; }
    public boolean allowList() { return allowList; }
    public void toggleMode() { allowList = !allowList; }
    public String tag(int index) { return tags[index]; }
    public void setTag(int index, String tag) { tags[index] = tag; }

    public boolean allows(ItemStack result) {
        if (result.isEmpty()) return true;
        for (int index = 0; index < SIZE; index++) {
            ItemStack item = items.getItem(index);
            if (item.isEmpty()) continue;
            String tag = tags[index];
            if (tag == null ? PylonItemRules.exactlyEqual(item, result) : Platform.itemTagged(result, tag)) return allowList;
        }
        return !allowList;
    }

    String save(Level level) {
        var rows = new StringJoiner("\n");
        rows.add(allowList ? "1" : "0");
        for (int index = 0; index < SIZE; index++) {
            ItemStack item = items.getItem(index);
            if (item.isEmpty()) continue;
            rows.add(index + "|" + (tags[index] == null ? "" : tags[index]) + "|" +
                IntegrationState.escape(Platform.writeItem(level, item)));
        }
        return rows.length() == 1 && !allowList ? "" : rows.toString();
    }

    void load(Level level, String saved) {
        var rows = saved.split("\n");
        allowList = rows[0].equals("1");
        for (int index = 1; index < rows.length; index++) {
            var columns = rows[index].split("\\|", 3);
            if (columns.length != 3) continue;
            try {
                int slot = Integer.parseInt(columns[0]);
                if (slot < 0 || slot >= SIZE) continue;
                var item = Platform.readItem(level, IntegrationState.unescape(columns[2]));
                if (item.isEmpty()) continue;
                items.setItem(slot, item.copyWithCount(1));
                if (!columns[1].isEmpty() && Platform.itemTagged(item, columns[1])) tags[slot] = columns[1];
            } catch (NumberFormatException ignored) {
                // Ignore malformed slots loaded from disk.
            }
        }
    }
}
