package dev.activityv4.ui.screen;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;

public final class DraggableScreens {
    static final Map<Screen, int[]> positions = new WeakHashMap<Screen, int[]>();
    static Screen dragging;
    static double grabOffsetX;
    static double grabOffsetY;
    static boolean registered;

    static int[] pos(Screen screen) {
        return positions.computeIfAbsent(screen, ignoredScreen -> new int[2]);
    }

    public static int screenOffsetX(Screen screen) {
        return DraggableScreens.pos(screen)[0];
    }

    public static int screenOffsetY(Screen screen) {
        return DraggableScreens.pos(screen)[1];
    }

    static int read(Screen screen, String fieldName) {
        try {
            Field field = screen.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.getInt(screen);
        }
        catch (ReflectiveOperationException reflectionError) {
            throw new IllegalStateException(reflectionError);
        }
    }

    static void write(Screen screen, String fieldName, int newValue) {
        try {
            Field field = screen.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.setInt(screen, newValue);
        }
        catch (ReflectiveOperationException reflectionError) {
            throw new IllegalStateException(reflectionError);
        }
    }

    static int width(Screen screen) {
        return screen instanceof HomeMenuScreen ? 312 : DraggableScreens.read(screen, "panelWidth");
    }

    static int height(Screen screen) {
        return screen instanceof HomeMenuScreen ? 200 : DraggableScreens.read(screen, "height");
    }

    static int panelLeft(Screen screen) {
        return screen instanceof HomeMenuScreen ? screen.width / 2 - 156 + DraggableScreens.screenOffsetX(screen) : DraggableScreens.read(screen, "left");
    }

    static int panelTop(Screen screen) {
        return screen instanceof HomeMenuScreen ? screen.height / 2 - 100 + DraggableScreens.screenOffsetY(screen) : DraggableScreens.read(screen, "top");
    }

    static boolean eligible(Screen screen) {
        return screen instanceof HomeMenuScreen || screen instanceof ActivityMenuScreen;
    }

    public static void layout(Screen screen) {
        if (!DraggableScreens.eligible(screen)) {
            return;
        }
        int[] offset = DraggableScreens.pos(screen);
        int panelWidth = DraggableScreens.width(screen);
        int panelHeight = DraggableScreens.height(screen);
        if (panelWidth <= 0 || panelHeight <= 0) {
            return;
        }
        int baseLeft = (screen.width - panelWidth) / 2;
        int baseTop = (screen.height - panelHeight) / 2;
        offset[0] = Math.max(4 - baseLeft, Math.min(offset[0], Math.max(4, screen.width - panelWidth - 4) - baseLeft));
        offset[1] = Math.max(4 - baseTop, Math.min(offset[1], Math.max(4, screen.height - panelHeight - 4) - baseTop));
        if (screen instanceof ActivityMenuScreen) {
            int railWidth = DraggableScreens.read(screen, "sidebarWidth");
            for (Element element : screen.children()) {
                ClickableWidget railButton;
                if (!(element instanceof ClickableWidget) || (railButton = (ClickableWidget)element).getX() != baseLeft + railWidth + 8 || railButton.getWidth() <= 100) continue;
                railButton.setX(baseLeft + railWidth + 12);
                railButton.setWidth(panelWidth - railWidth - 24);
            }
            DraggableScreens.write(screen, "left", baseLeft + offset[0]);
            DraggableScreens.write(screen, "top", baseTop + offset[1]);
        }
        DraggableScreens.shiftWidgets(screen, offset[0], offset[1]);
    }

    static void shiftWidgets(Screen screen, int deltaX, int deltaY) {
        for (Element element : screen.children()) {
            if (!(element instanceof ClickableWidget)) continue;
            ClickableWidget movedWidget = (ClickableWidget)element;
            movedWidget.setX(movedWidget.getX() + deltaX);
            movedWidget.setY(movedWidget.getY() + deltaY);
        }
    }

    static void move(Screen screen, double mouseX, double mouseY) {
        int oldX = DraggableScreens.panelLeft(screen);
        int oldY = DraggableScreens.panelTop(screen);
        int newX = Math.max(4, Math.min((int)Math.round(mouseX - grabOffsetX), Math.max(4, screen.width - DraggableScreens.width(screen) - 4)));
        int newY = Math.max(4, Math.min((int)Math.round(mouseY - grabOffsetY), Math.max(4, screen.height - DraggableScreens.height(screen) - 4)));
        int shiftX = newX - oldX;
        int shiftY = newY - oldY;
        int[] horizontalOffset = DraggableScreens.pos(screen);
        horizontalOffset[0] = horizontalOffset[0] + shiftX;
        int[] verticalOffset = DraggableScreens.pos(screen);
        verticalOffset[1] = verticalOffset[1] + shiftY;
        DraggableScreens.shiftWidgets(screen, shiftX, shiftY);
        if (screen instanceof ActivityMenuScreen) {
            DraggableScreens.write(screen, "left", newX);
            DraggableScreens.write(screen, "top", newY);
        }
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ScreenEvents.AFTER_INIT.register((initClient, initScreen, scaledWidth, scaledHeight) -> {
            if (!DraggableScreens.eligible(initScreen)) {
                return;
            }
            ScreenMouseEvents.allowMouseClick(initScreen).register((clickedScreen, click) -> {
                if (click.button() != 0) {
                    return true;
                }
                double clickX = click.x();
                double clickY = click.y();
                if (clickX < (double)DraggableScreens.panelLeft(initScreen) || clickX >= (double)(DraggableScreens.panelLeft(initScreen) + DraggableScreens.width(initScreen)) || clickY < (double)DraggableScreens.panelTop(initScreen) || clickY >= (double)(DraggableScreens.panelTop(initScreen) + 34)) {
                    return true;
                }
                for (Element element : initScreen.children()) {
                    ClickableWidget hoveredWidget;
                    if (!(element instanceof ClickableWidget) || !(hoveredWidget = (ClickableWidget)element).isMouseOver(clickX, clickY)) continue;
                    return true;
                }
                dragging = initScreen;
                grabOffsetX = clickX - (double)DraggableScreens.panelLeft(initScreen);
                grabOffsetY = clickY - (double)DraggableScreens.panelTop(initScreen);
                return false;
            });
            ScreenMouseEvents.allowMouseDrag(initScreen).register((draggedScreen, dragClick, dragDeltaX, dragDeltaY) -> {
                if (dragging != initScreen || dragClick.button() != 0) {
                    return true;
                }
                DraggableScreens.move(initScreen, dragClick.x(), dragClick.y());
                return false;
            });
            ScreenMouseEvents.allowMouseRelease(initScreen).register((releasedScreen, releaseClick) -> {
                if (dragging != initScreen || releaseClick.button() != 0) {
                    return true;
                }
                DraggableScreens.move(initScreen, releaseClick.x(), releaseClick.y());
                dragging = null;
                return false;
            });
            ScreenEvents.remove(initScreen).register(removedScreen -> {
                if (dragging == initScreen) {
                    dragging = null;
                }
            });
        });
    }
}
