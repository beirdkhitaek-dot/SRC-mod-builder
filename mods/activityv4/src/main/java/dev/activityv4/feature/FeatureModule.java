package dev.activityv4.feature;

import dev.activityv4.event.EventBus;
import dev.activityv4.event.EventPriority;
import dev.activityv4.feature.option.OptionRegistry;
import dev.activityv4.feature.option.SettingsChangeNotifier;
import dev.activityv4.util.ActivityLog;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

public abstract class FeatureModule {
    protected static final MinecraftClient CLIENT = MinecraftClient.getInstance();
    private static final int CHAT_PREFIX_COLOR = 16735354;
    private static final int INFO_TEXT_COLOR = 0xE6E6E6;
    private static final int WARNING_TEXT_COLOR = 16757596;
    public final FeatureCategory category;
    public final String moduleId;
    public final String displayName;
    public final String summary;
    public final OptionRegistry optionRegistry = new OptionRegistry();
    public final ModuleKeybind keybind = new ModuleKeybind();
    private volatile boolean enabled;
    private final Object listenerOwner = new Object();
    private final List<ListenerRegistration<?>> registrations = new ArrayList();

    protected FeatureModule(FeatureCategory moduleCategory, String id, String name, String descriptionText) {
        this.category = moduleCategory;
        this.moduleId = id;
        this.displayName = name;
        this.summary = descriptionText;
    }

    protected final <E> void listen(Class<E> type, Consumer<? super E> listener) {
        this.listenWithPriority(type, EventPriority.NORMAL, listener);
    }

    protected final <E> void listenWithPriority(Class<E> type, EventPriority order, Consumer<? super E> listener) {
        ListenerRegistration<E> registration = new ListenerRegistration<E>(type, order, listener);
        this.registrations.add(registration);
        if (this.enabled) {
            registration.subscribe(this.listenerOwner);
        }
    }

    protected final <E> void listenAlways(Class<E> type, Consumer<? super E> listener) {
        EventBus.subscribeWithPriority(this, type, EventPriority.NORMAL, listener);
    }

    public final boolean isEnabled() {
        return this.enabled;
    }

    public final void toggle() {
        this.setEnabled(!this.enabled);
    }

    public final void setEnabled(boolean shouldEnable) {
        if (shouldEnable == this.enabled) {
            return;
        }
        this.enabled = shouldEnable;
        if (shouldEnable) {
            for (ListenerRegistration<?> registration : this.registrations) {
                registration.subscribe(this.listenerOwner);
            }
            this.runGuarded(this::onEnable);
        } else {
            EventBus.unsubscribeAll(this.listenerOwner);
            this.runGuarded(this::onDisable);
        }
        SettingsChangeNotifier.notifyChanged();
    }

    final void restoreEnabled(boolean wasEnabled) {
        if (wasEnabled) {
            this.setEnabled(true);
        }
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    protected void onServerJoin() {
    }

    protected void onServerLeave() {
    }

    final void handleServerJoin() {
        if (this.enabled) {
            this.runGuarded(this::onServerJoin);
        }
    }

    final void handleServerLeave() {
        if (this.enabled) {
            this.runGuarded(this::onServerLeave);
        }
    }

    public String warningMessage() {
        return null;
    }

    protected final void sendInfo(String format, Object ... formatArgs) {
        this.sendChat(formatArgs.length == 0 ? format : String.format(format, formatArgs), 0xE6E6E6);
    }

    protected final void sendWarning(String format, Object ... formatArgs) {
        this.sendChat(formatArgs.length == 0 ? format : String.format(format, formatArgs), 16757596);
    }

    private void sendChat(String message, int color) {
        ActivityLog.LOGGER.info("[{}] {}", (Object)this.displayName, (Object)message);
        Runnable showInChat = () -> {
            if (FeatureModule.CLIENT.inGameHud != null && FeatureModule.CLIENT.player != null) {
                MutableText chatLine = Text.literal("[Activity v4] ").withColor(16735354).append(Text.literal(message).withColor(color));
                FeatureModule.CLIENT.inGameHud.getChatHud().addMessage(chatLine);
            }
        };
        if (CLIENT.isOnThread()) {
            showInChat.run();
        } else {
            CLIENT.execute(showInChat);
        }
    }

    public final void disableAfterError(Throwable error) {
        ActivityLog.LOGGER.error("[{}] stopped after an error", (Object)this.displayName, (Object)error);
        CLIENT.execute(() -> {
            if (this.enabled) {
                this.enabled = false;
                EventBus.unsubscribeAll(this.listenerOwner);
                try {
                    this.onDisable();
                }
                catch (Throwable stopError) {
                    ActivityLog.LOGGER.error("[{}] also failed while stopping", (Object)this.displayName, (Object)stopError);
                }
                this.sendWarning("%s stopped after an error: %s (details in the log).", this.displayName, String.valueOf(error));
                SettingsChangeNotifier.notifyChanged();
            }
        });
    }

    private void runGuarded(Runnable action) {
        try {
            action.run();
        }
        catch (Throwable error) {
            this.disableAfterError(error);
        }
    }

    private record ListenerRegistration<E>(Class<E> eventType, EventPriority priority, Consumer<? super E> handler) {
        void subscribe(Object owner) {
            EventBus.subscribeWithPriority(owner, this.eventType, this.priority, this.handler);
        }
    }
}
