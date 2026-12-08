package io.github._1nsaneeee.mcmc.integration;

import io.github._1nsaneeee.mcmc.McmcMod;
import net.neoforged.fml.ModList;

/**
 * Central optional-integration detection. Never imports third-party mod classes directly.
 */
public final class IntegrationBootstrap {
    public static final String FTB_QUESTS_MOD_ID = "ftbquests";
    public static final String JEI_MOD_ID = "jei";
    public static final String KUBEJS_MOD_ID = "kubejs";
    public static final String KUBEGROOVY_MOD_ID = "kubegroovy";
    public static final String PATCHOULI_MOD_ID = "patchouli";
    public static final String GUIDEME_MOD_ID = "guideme";

    private IntegrationBootstrap() {
    }

    public static boolean isFtbQuestsLoaded() {
        return ModList.get().isLoaded(FTB_QUESTS_MOD_ID);
    }

    public static boolean isJeiLoaded() {
        return ModList.get().isLoaded(JEI_MOD_ID);
    }

    public static boolean isKubeJsLoaded() {
        return ModList.get().isLoaded(KUBEJS_MOD_ID);
    }

    public static boolean isKubeGroovyLoaded() {
        return ModList.get().isLoaded(KUBEGROOVY_MOD_ID);
    }

    public static boolean isPatchouliLoaded() {
        return ModList.get().isLoaded(PATCHOULI_MOD_ID);
    }

    public static boolean isGuideMeLoaded() {
        return ModList.get().isLoaded(GUIDEME_MOD_ID);
    }

    public static void logDetectedIntegrations() {
        McmcMod.LOGGER.info(
                "Optional integrations detected -> ftbquests={}, jei={}, kubejs={}, kubegroovy={}, patchouli={}, guideme={}",
                isFtbQuestsLoaded(),
                isJeiLoaded(),
                isKubeJsLoaded(),
                isKubeGroovyLoaded(),
                isPatchouliLoaded(),
                isGuideMeLoaded()
        );
    }
}
