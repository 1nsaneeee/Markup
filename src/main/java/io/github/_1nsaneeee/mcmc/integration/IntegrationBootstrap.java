package io.github._1nsaneeee.mcmc.integration;

import io.github._1nsaneeee.mcmc.McmcMod;
import net.neoforged.fml.ModList;

/**
 * Central optional-integration detection. Never imports third-party mod classes directly.
 */
public final class IntegrationBootstrap {
    public static final String FTB_QUESTS_MOD_ID = "ftbquests";
    public static final String JEI_MOD_ID = "jei";
    public static final String EMI_MOD_ID = "emi";
    public static final String PATCHOULI_MOD_ID = "patchouli";
    public static final String PONDER_MOD_ID = "ponder";
    public static final String GUIDEME_MOD_ID = "guideme";

    private IntegrationBootstrap() {
    }

    public static boolean isFtbQuestsLoaded() {
        return ModList.get().isLoaded(FTB_QUESTS_MOD_ID);
    }

    public static boolean isJeiLoaded() {
        return ModList.get().isLoaded(JEI_MOD_ID);
    }

    public static boolean isEmiLoaded() {
        return ModList.get().isLoaded(EMI_MOD_ID);
    }

    public static boolean isPatchouliLoaded() {
        return ModList.get().isLoaded(PATCHOULI_MOD_ID);
    }

    public static boolean isPonderLoaded() {
        return ModList.get().isLoaded(PONDER_MOD_ID);
    }

    public static boolean isGuideMeLoaded() {
        return ModList.get().isLoaded(GUIDEME_MOD_ID);
    }

    public static void logDetectedIntegrations() {
        McmcMod.LOGGER.info(
                "Optional integrations detected -> ftbquests={}, jei={}, emi={}, patchouli={}, ponder={}, guideme={}",
                isFtbQuestsLoaded(),
                isJeiLoaded(),
                isEmiLoaded(),
                isPatchouliLoaded(),
                isPonderLoaded(),
                isGuideMeLoaded()
        );
    }
}
