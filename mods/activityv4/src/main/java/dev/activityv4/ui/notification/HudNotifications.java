package dev.activityv4.ui.notification;

import dev.activityv4.ui.animation.AnimationCategory;
import dev.activityv4.ui.animation.AnimationClock;
import dev.activityv4.ui.animation.AnimationRegistry;
import dev.activityv4.ui.animation.AnimationSpec;
import dev.activityv4.ui.animation.Tween;
import dev.activityv4.ui.draw.CardTextRenderer;
import dev.activityv4.ui.draw.GuiQuadBatch;
import dev.activityv4.ui.draw.ThemedShapes;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

public final class HudNotifications {
    public static final long DEFAULT_LIFETIME_MS = 3200L;
    public static final int MAX_VISIBLE = 5;
    private static final int CARD_WIDTH = 150;
    private static final int SCREEN_MARGIN = 6;
    private static final int CARD_SPACING = 4;
    private static final int ICON_Y = 6;
    private static final int ICON_X = 10;
    private static final ConcurrentLinkedQueue<Notification> INCOMING = new ConcurrentLinkedQueue();
    private static final List<Notification> VISIBLE = new ArrayList<Notification>();
    private static final List<Notification> WAITING = new ArrayList<Notification>();
    private static volatile boolean notificationsEnabled = true;
    private static volatile boolean moduleToggleAlerts = true;
    private static volatile ScreenCorner corner = ScreenCorner.TopRight;
    private static volatile double lifetimeSeconds = 3.2;
    private static long lastFrameId = -1L;

    private HudNotifications() {
    }

    public static Notification info(String title, String message) {
        return HudNotifications.enqueue(new Notification(null, NotificationType.INFO, title, message));
    }

    public static Notification success(String title, String message) {
        return HudNotifications.enqueue(new Notification(null, NotificationType.SUCCESS, title, message));
    }

    public static Notification warning(String title, String message) {
        return HudNotifications.enqueue(new Notification(null, NotificationType.WARNING, title, message));
    }

    public static Notification error(String title, String message) {
        return HudNotifications.enqueue(new Notification(null, NotificationType.ERROR, title, message));
    }

    public static Notification push(Object key, NotificationType type, String title, String message) {
        return HudNotifications.enqueue(new Notification(key, type, title, message));
    }

    public static Notification pushProgress(String title, String message) {
        Notification notification = new Notification(null, NotificationType.INFO, title, message);
        notification.sticky = true;
        notification.progress = 0.0;
        return HudNotifications.enqueue(notification);
    }

    public static void pushModuleToggle(Object key, String moduleName, boolean enabled) {
        if (moduleToggleAlerts) {
            HudNotifications.enqueue(new Notification(key, enabled ? NotificationType.ON : NotificationType.OFF, moduleName, enabled ? "Enabled" : "Disabled"));
        }
    }

    private static Notification enqueue(Notification notification) {
        if (notificationsEnabled) {
            INCOMING.add(notification);
        }
        return notification;
    }

    public static void dismissAll() {
        INCOMING.clear();
        for (Notification shown : VISIBLE) {
            shown.dismiss();
        }
        WAITING.clear();
    }

    public static void configure(boolean showNotifications, boolean showModuleToggles, ScreenCorner screenCorner, double durationSeconds) {
        notificationsEnabled = showNotifications;
        moduleToggleAlerts = showModuleToggles;
        corner = screenCorner;
        lifetimeSeconds = durationSeconds;
        if (!showNotifications) {
            INCOMING.clear();
        }
    }

    public static void renderAll(DrawContext context, int screenWidth, int screenHeight) {
        long frameId = AnimationClock.frameNumber();
        if (frameId != lastFrameId) {
            lastFrameId = frameId;
            HudNotifications.processQueue();
            if (!VISIBLE.isEmpty()) {
                double now = AnimationClock.nowSeconds();
                ScreenCorner screenCorner = corner;
                boolean alignRight = screenCorner == ScreenCorner.TopRight || screenCorner == ScreenCorner.BottomRight;
                boolean alignBottom = screenCorner == ScreenCorner.BottomRight || screenCorner == ScreenCorner.BottomLeft;
                float stackOffset = 0.0f;
                Iterator<Notification> notificationIterator = VISIBLE.iterator();
                while (notificationIterator.hasNext()) {
                    Notification notification = notificationIterator.next();
                    if (!notification.leaving && !notification.sticky && now >= notification.expiresAt) {
                        notification.leaving = true;
                    }
                    if (notification.dismissRequested) {
                        notification.leaving = true;
                    }
                    float slideAmount = notification.getSlideAnimation().animateTo(notification.leaving ? 0.0 : 1.0, notification.leaving ? AnimationSpec.HUD_EXIT : AnimationSpec.HUD_ENTER).sampleFloat();
                    if (notification.leaving && notification.getSlideAnimation().isSettled()) {
                        notificationIterator.remove();
                        AnimationRegistry.removeOwner(notification);
                        continue;
                    }
                    int cardHeight = notification.getCardHeight();
                    float animatedOffset = AnimationRegistry.animate(notification, "slot", stackOffset, AnimationSpec.HUD_SLOT_MOVE);
                    HudNotifications.drawNotification(context, notification, screenWidth, screenHeight, alignRight, alignBottom, animatedOffset, slideAmount, now);
                    stackOffset += (float)(cardHeight + 4) * (notification.leaving ? slideAmount : 1.0f);
                }
            }
        }
    }

    private static void processQueue() {
        Notification incoming;
        while ((incoming = INCOMING.poll()) != null) {
            Notification existing;
            Notification notification = existing = incoming.key == null ? null : HudNotifications.findByKey(incoming.key);
            if (existing != null) {
                existing.mergeFrom(incoming);
                continue;
            }
            WAITING.add(incoming);
        }
        int activeCount = 0;
        for (Notification shown : VISIBLE) {
            if (shown.leaving) continue;
            ++activeCount;
        }
        while (activeCount < 5 && !WAITING.isEmpty()) {
            Notification next = WAITING.remove(0);
            next.startLifetime(lifetimeSeconds);
            VISIBLE.add(next);
            ++activeCount;
        }
        while (WAITING.size() > 12) {
            WAITING.remove(0);
        }
    }

    private static Notification findByKey(Object key) {
        for (Notification shown : VISIBLE) {
            if (shown.leaving || !key.equals(shown.key)) continue;
            return shown;
        }
        for (Notification queued : WAITING) {
            if (!key.equals(queued.key)) continue;
            return queued;
        }
        return null;
    }

    private static void drawNotification(DrawContext context, Notification notification, int screenWidth, int screenHeight, boolean alignRight, boolean alignBottom, float stackOffset, float slideAmount, double now) {
        int cardHeight = notification.getCardHeight();
        float slideDistance = (float)(28.0 * AnimationClock.motionScale(AnimationCategory.HUD));
        float drawX = alignRight ? (float)(screenWidth - 6 - 150) + (1.0f - slideAmount) * slideDistance : 6.0f - (1.0f - slideAmount) * slideDistance;
        float drawY = alignBottom ? (float)(screenHeight - 6 - cardHeight) - stackOffset : 6.0f + stackOffset;
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(drawX, drawY);
        GuiQuadBatch.pushAlpha(slideAmount);
        try {
            ThemedShapes.drawCardFrame(context, 0, 0, 150, cardHeight);
            int accentColor = notification.type.color;
            ThemedShapes.fillRoundedRect(context, 3, 4, 5, cardHeight - 4, 1, 15, accentColor, accentColor);
            float flashStrength = AnimationRegistry.peekValue(notification, "rewrite");
            if (flashStrength > 0.01f) {
                int flashColor = Math.round(flashStrength * 56.0f) << 24 | accentColor & 0xFFFFFF;
                ThemedShapes.fillRoundedRect(context, 1, 1, 149, cardHeight - 1, 3, 15, flashColor, flashColor);
            }
            HudNotifications.drawTypeIcon(context, notification.type, 10, 6, accentColor);
            CardTextRenderer.drawString(context, CardTextRenderer.trimString(notification.title, 120), 21.0f, 5.0f, -1, true);
            int lineY = 16;
            for (String line : notification.getMessageLines()) {
                CardTextRenderer.drawString(context, line, 21.0f, lineY, -2248520, true);
                lineY = (byte)(lineY + 10);
            }
            double barFraction = notification.progress >= 0.0 ? notification.animatedProgress() : (notification.sticky ? -1.0 : Math.clamp((notification.expiresAt - now) / notification.lifetime, 0.0, 1.0));
            if (barFraction >= 0.0) {
                int barWidth = 142;
                ThemedShapes.fillRoundedRect(context, 4, cardHeight - 3, 4 + barWidth, cardHeight - 2, 0, 0, 0x30FFFFFF, 0x30FFFFFF);
                int filledWidth = (int)Math.round((double)barWidth * barFraction);
                if (filledWidth > 0) {
                    ThemedShapes.fillRoundedRect(context, 4, cardHeight - 3, 4 + filledWidth, cardHeight - 2, 0, 0, accentColor, accentColor);
                }
            }
        }
        finally {
            GuiQuadBatch.popAlpha();
            matrices.popMatrix();
        }
    }

    private static void drawTypeIcon(DrawContext context, NotificationType iconType, int iconX, int iconY, int iconColor) {
        GuiQuadBatch shapeBatch = GuiQuadBatch.createSolid(context);
        switch (iconType.ordinal()) {
            case 0: {
                shapeBatch.addRect(iconX + 3, iconY, iconX + 4, iconY + 1, iconColor);
                shapeBatch.addRect(iconX + 3, iconY + 2, iconX + 4, iconY + 7, iconColor);
                break;
            }
            case 1: {
                shapeBatch.addRect(iconX, iconY + 3, iconX + 1, iconY + 5, iconColor);
                shapeBatch.addRect(iconX + 1, iconY + 4, iconX + 2, iconY + 6, iconColor);
                shapeBatch.addRect(iconX + 2, iconY + 5, iconX + 3, iconY + 7, iconColor);
                shapeBatch.addRect(iconX + 3, iconY + 4, iconX + 4, iconY + 6, iconColor);
                shapeBatch.addRect(iconX + 4, iconY + 3, iconX + 5, iconY + 5, iconColor);
                shapeBatch.addRect(iconX + 5, iconY + 2, iconX + 6, iconY + 4, iconColor);
                shapeBatch.addRect(iconX + 6, iconY + 1, iconX + 7, iconY + 3, iconColor);
                break;
            }
            case 2: {
                shapeBatch.addRect(iconX + 3, iconY, iconX + 4, iconY + 5, iconColor);
                shapeBatch.addRect(iconX + 3, iconY + 6, iconX + 4, iconY + 7, iconColor);
                break;
            }
            case 3: {
                for (int step = 0; step < 7; ++step) {
                    shapeBatch.addRect(iconX + step, iconY + step, iconX + step + 1, iconY + step + 1, iconColor);
                    shapeBatch.addRect(iconX + 6 - step, iconY + step, iconX + 7 - step, iconY + step + 1, iconColor);
                }
                break;
            }
            case 4: {
                shapeBatch.addRect(iconX + 2, iconY + 1, iconX + 5, iconY + 6, iconColor);
                shapeBatch.addRect(iconX + 1, iconY + 2, iconX + 6, iconY + 5, iconColor);
                break;
            }
            case 5: {
                shapeBatch.addRect(iconX + 2, iconY + 1, iconX + 5, iconY + 2, iconColor);
                shapeBatch.addRect(iconX + 2, iconY + 5, iconX + 5, iconY + 6, iconColor);
                shapeBatch.addRect(iconX + 1, iconY + 2, iconX + 2, iconY + 5, iconColor);
                shapeBatch.addRect(iconX + 5, iconY + 2, iconX + 6, iconY + 5, iconColor);
            }
        }
        shapeBatch.submit(context);
    }

    public static final class Notification {
        final Object key;
        volatile NotificationType type;
        volatile String title;
        volatile String message;
        volatile double progress = -1.0;
        volatile boolean sticky;
        volatile boolean dismissRequested;
        boolean leaving;
        double expiresAt;
        double lifetime;
        private List<String> wrappedLines;
        private String wrappedSource;
        private Tween slideAnimation;
        private volatile boolean completed;

        Notification(Object dedupeKey, NotificationType notificationType, String titleText, String messageText) {
            this.key = dedupeKey;
            this.type = notificationType;
            this.title = titleText == null ? "" : titleText;
            this.message = messageText == null ? "" : messageText;
        }

        public Notification setProgress(double fraction) {
            this.progress = Math.clamp(fraction, 0.0, 1.0);
            return this;
        }

        public Notification setMessage(String newMessage) {
            this.message = newMessage == null ? "" : newMessage;
            return this;
        }

        public Notification complete(NotificationType newType, String newMessage) {
            this.type = newType;
            this.message = newMessage == null ? "" : newMessage;
            this.progress = 1.0;
            this.completed = true;
            return this;
        }

        public void dismiss() {
            this.dismissRequested = true;
        }

        Tween getSlideAnimation() {
            if (this.slideAnimation == null) {
                this.slideAnimation = Tween.forToggle(AnimationSpec.HUD_ENTER, false);
            }
            return this.slideAnimation;
        }

        void startLifetime(double seconds) {
            this.lifetime = Math.max(0.8, seconds);
            this.expiresAt = AnimationClock.nowSeconds() + this.lifetime;
        }

        void mergeFrom(Notification update) {
            boolean changed = update.type != this.type || !update.message.equals(this.message) || !update.title.equals(this.title);
            this.type = update.type;
            this.title = update.title;
            this.message = update.message;
            this.progress = update.progress;
            this.sticky = update.sticky;
            if (this.lifetime > 0.0) {
                this.expiresAt = AnimationClock.nowSeconds() + this.lifetime;
            }
            if (changed) {
                AnimationRegistry.startFadingPulse(this, "rewrite", AnimationSpec.MODULE_REWRITE.withCategory(AnimationCategory.HUD));
            }
        }

        double animatedProgress() {
            if (this.completed && this.sticky) {
                this.sticky = false;
                this.expiresAt = AnimationClock.nowSeconds() + Math.min(this.lifetime, 2.0);
            }
            return AnimationRegistry.animateFrom(this, "progress", this.progress, 0.0, AnimationSpec.PROGRESS.withCategory(AnimationCategory.HUD));
        }

        List<String> getMessageLines() {
            String currentMessage = this.message;
            if (this.wrappedLines == null || !currentMessage.equals(this.wrappedSource)) {
                this.wrappedSource = currentMessage;
                this.wrappedLines = Notification.wrapMessage(currentMessage, 123);
            }
            return this.wrappedLines;
        }

        int getCardHeight() {
            return 16 + this.getMessageLines().size() * 10 + 5;
        }

        private static List<String> wrapMessage(String text, int maxWidth) {
            ArrayList<String> lines = new ArrayList<String>();
            if (text.isEmpty()) {
                return lines;
            }
            String currentLine = "";
            for (String word : text.split(" ")) {
                String candidateLine;
                if (currentLine.isEmpty()) {
                    candidateLine = word;
                } else {
                    String nextWord = word;
                    String lineSoFar = currentLine;
                    candidateLine = lineSoFar + " " + nextWord;
                }
                if (!currentLine.isEmpty() && CardTextRenderer.getStringWidth(candidateLine) > maxWidth) {
                    lines.add(currentLine);
                    currentLine = word;
                } else {
                    currentLine = candidateLine;
                }
                if (lines.size() == 3) break;
            }
            if (!currentLine.isEmpty() && lines.size() < 3) {
                lines.add(CardTextRenderer.trimString(currentLine, maxWidth));
            }
            return lines;
        }
    }

    public static enum NotificationType {
        INFO(-4879105),
        SUCCESS(-12724596),
        WARNING(-14249),
        ERROR(-1750963),
        ON(-12724596),
        OFF(-6648648);

        final int color;

        private NotificationType(int accentColor) {
            this.color = accentColor;
        }
    }

    public static enum ScreenCorner {
        TopRight("Top right"),
        TopLeft("Top left"),
        BottomRight("Bottom right"),
        BottomLeft("Bottom left");

        private final String title;

        private ScreenCorner(String displayTitle) {
            this.title = displayTitle;
        }

        public String toString() {
            return this.title;
        }
    }
}
