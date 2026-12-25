package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class ToggleOption
extends ConfigOption<Boolean, ToggleOption> {
    public ToggleOption(String optionKey, String optionDescription, boolean initialState) {
        super(optionKey, optionDescription, initialState);
    }

    public boolean isOn() {
        return this.currentValue;
    }

    public void flip() {
        this.set(this.currentValue == false);
    }

    @Override
    protected Boolean sanitize(Boolean state) {
        return state;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.currentValue);
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
            this.setSilently(element.getAsBoolean());
        }
    }
}
