package dev.activityv4.module.adapter;

import dev.activityv4.module.setting.NumberSetting;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ExtensionWidgets {
    public static List<CustomWidget> color(String colorName, NumberSetting[] channelSettings, BooleanSupplier visibility) {
        return List.of();
    }

    public record CustomWidget(String name, String type, List<String> options, List<Object> arguments, List<String> fields, Supplier<Object> read, Consumer<Object> write, BooleanSupplier visible) {
    }
}
