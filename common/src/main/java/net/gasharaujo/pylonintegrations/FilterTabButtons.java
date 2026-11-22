package net.gasharaujo.pylonintegrations;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public record FilterTabButtons(Button input, Button output) {
    public static FilterTabButtons add(int left, int top, Consumer<Button> add, IntConsumer select) {
        int y = top >= 18 ? top - 18 : top + 87;
        int height = top >= 18 ? 18 : 13;
        Button input = Button.builder(Component.translatable("menu.gash_super_pylons_integrations.input"),
            button -> select.accept(FilterTabs.INPUT_BUTTON)).bounds(left + 8, y, 79, height).build();
        Button output = Button.builder(Component.translatable("menu.gash_super_pylons_integrations.output"),
            button -> select.accept(FilterTabs.OUTPUT_BUTTON)).bounds(left + 89, y, 79, height).build();
        input.visible = output.visible = false;
        add.accept(input);
        add.accept(output);
        return new FilterTabButtons(input, output);
    }

    public void update(FilterTabs menu, boolean choosingTag) {
        input.visible = output.visible = menu.hasOutputTab();
        input.active = !choosingTag && menu.viewingOutput();
        output.active = !choosingTag && !menu.viewingOutput();
    }
}
