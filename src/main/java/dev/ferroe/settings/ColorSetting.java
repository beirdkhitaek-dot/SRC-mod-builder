package dev.ferroe.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, String description, int defaultArgb) {
        super(name, description, defaultArgb);
    }

    public int red() { return get() >> 16 & 255; }
    public int green() { return get() >> 8 & 255; }
    public int blue() { return get() & 255; }
    public int alpha() { return get() >>> 24 & 255; }

    public String hex() {
        return String.format("#%06X", get() & 0xFFFFFF);
    }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            value = element.getAsInt();
        }
    }
}
