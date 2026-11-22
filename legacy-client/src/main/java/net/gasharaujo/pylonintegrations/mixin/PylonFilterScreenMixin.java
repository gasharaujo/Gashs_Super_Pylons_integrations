package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.FilterTabButtons;
import net.gasharaujo.pylonintegrations.FilterTabs;
import net.gasharaujo.superpylons.block.PylonFilterMenu;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.gasharaujo.superpylons.client.PylonFilterScreen", remap = false)
abstract class PylonFilterScreenMixin extends AbstractContainerScreen<PylonFilterMenu> {
    @Shadow abstract boolean choosingTag();
    @Unique private FilterTabButtons gspi$tabs;

    protected PylonFilterScreenMixin(PylonFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = {"init", "m_7856_"}, at = @At("RETURN"))
    private void gspi$addTabs(CallbackInfo callback) {
        gspi$tabs = FilterTabButtons.add(leftPos, topPos, this::addRenderableWidget, button -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
            }
        });
        gspi$tabs.update((FilterTabs) (Object) menu, false);
    }

    @Inject(method = {"containerTick", "m_181908_"}, at = @At("RETURN"))
    private void gspi$refreshTabs(CallbackInfo callback) {
        if (gspi$tabs != null) gspi$tabs.update((FilterTabs) (Object) menu, choosingTag());
    }
}
