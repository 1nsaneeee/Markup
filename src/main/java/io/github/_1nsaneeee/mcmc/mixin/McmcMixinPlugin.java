package io.github._1nsaneeee.mcmc.mixin;

import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Conditional Mixin plugin so optional-host mixins are never applied when the host mod is absent.
 * Logs detected host versions at startup for clear diagnostics if a host mod changes internal signatures.
 */
public final class McmcMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("markup/mixins");
    private static final String FTB_QUESTS_MOD_ID = "ftbquests";
    private static final String PATCHOULI_MOD_ID = "patchouli";
    private static final String GUIDEME_MOD_ID = "guideme";
    private boolean ftbQuestsPresent;
    private boolean patchouliPresent;
    private boolean guideMePresent;

    @Override
    public void onLoad(String mixinPackage) {
        var loader = FMLLoader.getCurrentOrNull();
        var modList = loader == null ? null : loader.getLoadingModList();

        var ftbQuests = modList == null ? null : modList.getModFileById(FTB_QUESTS_MOD_ID);
        this.ftbQuestsPresent = ftbQuests != null;
        if (ftbQuests != null) {
            LOGGER.info("Detected optional host mod '{}' (version={}); enabling conditional mixins.", FTB_QUESTS_MOD_ID, ftbQuests.versionString());
        }

        var patchouli = modList == null ? null : modList.getModFileById(PATCHOULI_MOD_ID);
        this.patchouliPresent = patchouli != null;
        if (patchouli != null) {
            LOGGER.info("Detected optional host mod '{}' (version={}); enabling conditional mixins.", PATCHOULI_MOD_ID, patchouli.versionString());
        }

        var guideMe = modList == null ? null : modList.getModFileById(GUIDEME_MOD_ID);
        this.guideMePresent = guideMe != null;
        if (guideMe != null) {
            LOGGER.info("Detected optional host mod '{}' (version={}); enabling conditional mixins.", GUIDEME_MOD_ID, guideMe.versionString());
        }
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
