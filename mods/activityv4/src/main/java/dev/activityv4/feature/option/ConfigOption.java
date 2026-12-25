package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public abstract class ConfigOption<T, S extends ConfigOption<T, S>> {
    public final String key;
    public final String description;
    protected final T defaultValue;
    protected volatile T currentValue;
    private BooleanSupplier visibilityCondition = () -> true;
    private Consumer<T> changeListener;

    protected ConfigOption(String optionKey, String optionDescription, T initialValue) {
        this.key = Objects.requireNonNull(optionKey);
        this.description = optionDescription == null ? "" : optionDescription;
        this.defaultValue = this.sanitize(initialValue);
        this.currentValue = this.defaultValue;
    }

    private S self() {
        return (S)this;
    }

    public S visibleWhen(BooleanSupplier condition) {
        this.visibilityCondition = condition;
        return this.self();
    }

    public S onChange(Consumer<T> listener) {
        this.changeListener = listener;
        return this.self();
    }

    public final boolean applyJson(JsonElement element) {
        T previous = this.currentValue;
        this.readJson(element);
        T parsed = this.currentValue;
        this.currentValue = previous;
        return this.set(parsed);
    }

    public T get() {
        return this.currentValue;
    }

    public T getDefault() {
        return this.defaultValue;
    }

    public boolean set(T newValue) {
        T sanitized = this.sanitize(newValue);
        if (sanitized == null) {
            return false;
        }
        if (sanitized.equals(this.currentValue)) {
            return true;
        }
        this.currentValue = sanitized;
        if (this.changeListener != null) {
            this.changeListener.accept(sanitized);
        }
        SettingsChangeNotifier.notifyChanged();
        return true;
    }

    void setSilently(T newValue) {
        T sanitized = this.sanitize(newValue);
        if (sanitized != null) {
            this.currentValue = sanitized;
        }
    }

    public void resetToDefault() {
        this.set(this.defaultValue);
    }

    public boolean isDefault() {
        return Objects.equals(this.currentValue, this.defaultValue);
    }

    public boolean isVisible() {
        return this.visibilityCondition.getAsBoolean();
    }

    protected abstract T sanitize(T candidateValue);

    public abstract JsonElement toJson();

    public abstract void readJson(JsonElement savedJson);

    public String displayValue() {
        return String.valueOf(this.currentValue);
    }
}
