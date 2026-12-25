package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;

public final class ColorOption
extends ConfigOption<Integer, ColorOption> {
    public ColorOption(String optionKey, String optionDescription, int initialColor) {
        super(optionKey, optionDescription, initialColor);
    }

    public static int packArgb(int redChannel, int greenChannel, int blueChannel, int alphaChannel) {
        return (alphaChannel & 0xFF) << 24 | (redChannel & 0xFF) << 16 | (greenChannel & 0xFF) << 8 | blueChannel & 0xFF;
    }

    public int argb() {
        return this.currentValue;
    }

    public int red() {
        return this.currentValue >> 16 & 0xFF;
    }

    public int green() {
        return this.currentValue >> 8 & 0xFF;
    }

    public int blue() {
        return this.currentValue & 0xFF;
    }

    public int alpha() {
        return this.currentValue >>> 24;
    }

    @Override
    protected Integer sanitize(Integer color) {
        return color;
    }

    @Override
    public String displayValue() {
        return String.format(Locale.ROOT, "#%08X", this.currentValue);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.displayValue());
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            String hex = element.getAsString().trim();
            if (hex.startsWith("#")) {
                hex = hex.substring(1);
            }
            try {
                long parsed = Long.parseLong(hex, 16);
                this.setSilently(hex.length() <= 6 ? (int)(0xFF000000L | parsed) : (int)parsed);
            }
            catch (NumberFormatException ignored) {
                // Ignored.
            }
        }
    }
}
