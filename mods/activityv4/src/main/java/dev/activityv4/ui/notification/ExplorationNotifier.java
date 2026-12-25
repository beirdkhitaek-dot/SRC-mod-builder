package dev.activityv4.ui.notification;

import dev.activityv4.ExplorationInit;

public final class ExplorationNotifier {
    public static void info(String title, String message) {
        String body = message;
        String heading = title;
        ExplorationInit.showChatMessage(heading + " \u2022 " + body);
    }

    public static void warn(String warningTitle, String warningMessage) {
        ExplorationNotifier.info(warningTitle, warningMessage);
    }
}
