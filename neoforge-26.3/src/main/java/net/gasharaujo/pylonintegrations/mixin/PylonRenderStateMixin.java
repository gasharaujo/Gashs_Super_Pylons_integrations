package net.gasharaujo.pylonintegrations.mixin;

import net.gasharaujo.pylonintegrations.CogwheelRenderState;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(value = SuperPylonRenderer.State.class, remap = false)
abstract class PylonRenderStateMixin implements CogwheelRenderState {
    @Unique private final ItemStackRenderState gspi$model = new ItemStackRenderState();
    @Unique private final ItemStackRenderState[] gspi$petals = {
        new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()
    };

    @Override public ItemStackRenderState gspi$cogwheel() { return gspi$model; }
    @Override public ItemStackRenderState[] gspi$petals() { return gspi$petals; }
}
