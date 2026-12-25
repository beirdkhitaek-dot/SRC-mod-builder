package dev.activityv4.event;

import net.minecraft.client.gui.screen.Screen;

public final class InputEvents {
    private InputEvents() {
    }

    public static final class ScreenOpenEvent
    extends CancellableEvent {
        public final Screen screen;

        public ScreenOpenEvent(Screen screen) {
            this.screen = screen;
        }
    }

    public static final class KeyInputEvent
    extends CancellableEvent {
        public final int key;
        public final int scanCode;
        public final int modifiers;
        public final int action;

        public KeyInputEvent(int key, int scanCode, int modifiers, int action) {
            this.key = key;
            this.scanCode = scanCode;
            this.modifiers = modifiers;
            this.action = action;
        }

        public boolean isPress() {
            return this.action == 1;
        }
    }

    public static final class MouseButtonEvent
    extends CancellableEvent {
        public final int button;
        public final int action;

        public MouseButtonEvent(int button, int action) {
            this.button = button;
            this.action = action;
        }
    }
}
