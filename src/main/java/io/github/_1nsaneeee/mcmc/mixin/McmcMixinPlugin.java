package io.github._1nsaneeee.mcmc.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Conditional Mixin plugin so optional-host mixins are never applied when the host mod is absent.
 * Kept inside the dedicated mixin package so non-mixin classes under integration.* remain freely referenceable.
 */
public final class McmcMixinPlugin implements IMixinConfigPlugin {
    private static final String FTB_QUESTS_MOD_ID = "ftbquests";
    private static final String PATCHOULI_MOD_ID = "patchouli";
    private static final String GUIDEME_MOD_ID = "guideme";
    private boolean ftbQuestsPresent;
    private boolean patchouliPresent;
    private boolean guideMePresent;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList modList = LoadingModList.get();
        this.ftbQuestsPresent = modList != null && modList.getModFileById(FTB_QUESTS_MOD_ID) != null;
        this.patchouliPresent = modList != null && modList.getModFileById(PATCHOULI_MOD_ID) != null;
        this.guideMePresent = modList != null && modList.getModFileById(GUIDEME_MOD_ID) != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains(".mixin.ftbquests.")) {
            return this.ftbQuestsPresent;
        }
        if (mixinClassName.contains(".mixin.patchouli.")) {
            return this.patchouliPresent;
        }
        if (mixinClassName.contains(".mixin.guideme.")) {
            return this.guideMePresent;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
