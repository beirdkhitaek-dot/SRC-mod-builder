package dev.activityv4.ui.notification;

import dev.activityv4.ui.draw.CardTextRenderer;
import dev.activityv4.ui.draw.ThemedShapes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

public final class FindAlertToast
implements Toast {
    private static final long DISPLAY_MILLIS = 6000L;
    private static final int TOAST_WIDTH = 176;
    private static final int TOAST_HEIGHT = 32;
    private static FindAlertToast current;
    private final ItemStack icon;
    private final String title;
    private Text detail;
    private int count = 1;
    private long shownAt = -1L;
    private boolean restart;
    private long now;
    private Toast.Visibility visibility = Toast.Visibility.SHOW;

    private FindAlertToast(ItemStack toastIcon, String toastTitle, Text toastDetail) {
        this.icon = toastIcon;
        this.title = toastTitle;
        this.detail = toastDetail;
    }

    public static void show(ItemStack itemIcon, String heading, Text detailText, boolean playSound) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (current != null && FindAlertToast.current.visibility == Toast.Visibility.SHOW && FindAlertToast.current.title.equals(heading)) {
                ++FindAlertToast.current.count;
                FindAlertToast.current.detail = detailText;
                FindAlertToast.current.restart = true;
            } else {
                current = new FindAlertToast(itemIcon, heading, detailText);
                client.getToastManager().add(current);
            }
            if (playSound) {
                client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.5f, 0.9f));
            }
        });
    }

    @Override
    public Toast.Visibility getVisibility() {
        return this.visibility;
    }

    @Override
    public void update(ToastManager manager, long time) {
        if (this.shownAt < 0L || this.restart) {
            this.shownAt = time;
            this.restart = false;
        }
        this.now = time;
        double displayDuration = 6000.0 * manager.getNotificationDisplayTimeMultiplier();
        this.visibility = (double)(time - this.shownAt) < displayDuration ? Toast.Visibility.SHOW : Toast.Visibility.HIDE;
    }

    @Override
    public void draw(DrawContext context, TextRenderer textRenderer, long startTime) {
        double remainingFraction;
        int barWidth;
        ThemedShapes.drawWindowFrame(context, 0, 0, 176, 32);
        context.drawItem(this.icon, 8, 8);
        CardTextRenderer.drawString(context, CardTextRenderer.trimString(this.title, 116), 30.0f, 7.0f, -15153, true);
        CardTextRenderer.drawOrderedText(context, CardTextRenderer.trimText(this.detail, 138), 30.0f, 18.0f, -1, true);
        if (this.count > 1) {
            int repeatCount = this.count;
            String countLabel = "x" + repeatCount;
            CardTextRenderer.drawString(context, countLabel, 168 - CardTextRenderer.getStringWidth(countLabel), 7.0f, -41862, true);
        }
        if ((barWidth = (int)Math.round(168.0 * (remainingFraction = 1.0 - Math.min(1.0, (double)(this.now - this.shownAt) / 6000.0)))) > 0) {
            ThemedShapes.fillRoundedRect(context, 4, 29, 4 + barWidth, 30, 1, 15, -1057006470, -1057006470);
        }
    }

    @Override
    public int getWidth() {
        return 176;
    }

    @Override
    public int getHeight() {
        return 32;
    }
}
