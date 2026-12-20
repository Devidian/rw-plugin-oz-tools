package de.omegazirkel.risingworld;

import net.risingworld.api.events.general.HttpRequestEvent;

/** Public native-web authorization API, deliberately outside the plugin listener hierarchy. */
public final class OZToolsNativeWebAccess {
    private OZToolsNativeWebAccess() {
    }

    public static boolean routesEnabled() {
        return OZTools.getSettings() != null && OZTools.getSettings().webAllowRoutes;
    }

    public static boolean authorize(HttpRequestEvent event) {
        return OZToolsRuntime.authorizeNativeWebRequest(event, false);
    }

    /** Require the paired Manager even when other routes allow anonymous access. */
    public static boolean authorizeManager(HttpRequestEvent event) {
        return OZToolsRuntime.authorizeNativeWebRequest(event, true);
    }
}
