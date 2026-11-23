package net.gasharaujo.pylonintegrations.mixin;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class IntegrationMixins implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        try {
            if (mixinClassName.endsWith(".ManaLifecycleMixin") || mixinClassName.endsWith(".BotaniaFlowerMixin")) {
                MixinService.getService().getBytecodeProvider().getClassNode("net.gasharaujo.superpylons.block.PylonBlockEntityBase");
            }
            var target = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
            return !mixinClassName.endsWith(".PylonUpgradeStampsMixin") ||
                target.methods.stream().anyMatch(method -> method.name.equals("stamps"));
        } catch (ClassNotFoundException | IOException ignored) {
            return false;
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
