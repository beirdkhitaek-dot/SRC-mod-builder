package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class TextOption
extends ConfigOption<String, TextOption> {
    private int maxLength = 256;

    public TextOption(String optionKey, String optionDescription, String initialText) {
        super(optionKey, optionDescription, initialText == null ? "" : initialText);
    }

    public TextOption limitLength(int limit) {
        this.maxLength = Math.max(1, limit);
        return this;
    }

    public int getMaxLength() {
        return this.maxLength;
    }

    @Override
    protected String sanitize(String text) {
        if (text == null) {
            return null;
        }
        return this.maxLength > 0 && text.length() > this.maxLength ? text.substring(0, this.maxLength) : text;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.currentValue);
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            this.setSilently(element.getAsString());
        }
    }
}
