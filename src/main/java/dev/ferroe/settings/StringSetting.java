package dev.ferroe.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class StringSetting extends Setting<String> {
    private final int maxLength;
    private final String placeholder;

    public StringSetting(String name, String description, String defaultValue) {
        this(name, description, defaultValue, 32, "");
    }

    public StringSetting(String name, String description, String defaultValue, int maxLength, String placeholder) {
        super(name, description, defaultValue);
        this.maxLength = maxLength;
        this.placeholder = placeholder;
    }

    public int getMaxLength() { return maxLength; }
    public String getPlaceholder() { return placeholder; }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            String s = element.getAsString();
            value = s.length() > maxLength ? s.substring(0, maxLength) : s;
        }
    }
}
