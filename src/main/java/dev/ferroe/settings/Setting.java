package dev.ferroe.settings;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

public abstract class Setting<T> {
    private final String name;
    private final String description;
    protected T value;
    protected final T defaultValue;
    private BooleanSupplier visibility = () -> true;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.value = defaultValue;
        this.defaultValue = defaultValue;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public T get() { return value; }

    public void set(T value) { this.value = value; }

    public void reset() { this.value = defaultValue; }

    public void visibleWhen(BooleanSupplier condition) { this.visibility = condition; }

    public boolean isVisible() { return visibility.getAsBoolean(); }

    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement element);
}
