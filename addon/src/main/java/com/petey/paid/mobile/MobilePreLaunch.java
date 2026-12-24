package com.petey.paid.mobile;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Runs before the game starts. On Pojav / Android it switches the client's ImGui menu off
 * (the client reads the "petey.plainmenu" property), so the touch menu is used and the
 * Dear ImGui natives are never touched. Pass -Dpetey.plainmenu=false to try ImGui anyway.
 */
public final class MobilePreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        try {
            if (MobileDetect.isMobile() && System.getProperty("petey.plainmenu") == null) {
                System.setProperty("petey.plainmenu", "true");
                System.out.println("[Petey+] Mobile launcher detected (" + MobileDetect.reason()
                        + "). ImGui menu is off, the touch menu is used. Type /petey to open it.");
            }
        } catch (Throwable t) {
            System.out.println("[Petey+] Mobile detection failed, carrying on: " + t);
        }
    }
}
