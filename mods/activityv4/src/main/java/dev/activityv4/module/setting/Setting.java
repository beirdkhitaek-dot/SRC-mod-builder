package dev.activityv4.module.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public abstract class Setting<T> {
    private final String name;
    private final String description;
    private final T defaultValue;
    protected T value;
    private BooleanSupplier visibility = () -> true;

    protected Setting(String settingName, String settingDescription, T initialValue) {
        this.name = settingName;
        this.description = settingDescription;
        this.defaultValue = initialValue;
        this.value = initialValue;
    }

    public <S extends Setting<T>> S visibleWhen(BooleanSupplier condition) {
        this.visibility = condition;
        return (S)this;
    }

    public boolean isVisible() {
        return this.visibility.getAsBoolean();
    }

    public void andVisibleWhen(BooleanSupplier extraCondition) {
        BooleanSupplier previousCondition = this.visibility;
        this.visibility = () -> previousCondition.getAsBoolean() && extraCondition.getAsBoolean();
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    public T get() {
        return this.value;
    }

    public void set(T newValue) {
        this.value = newValue;
    }

    public void reset() {
        this.set(this.defaultValue);
    }

    public T getDefault() {
        return this.defaultValue;
    }

    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement savedJson);
}
