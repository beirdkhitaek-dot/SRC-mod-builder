package dev.activityv4.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.math.RoundingMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public class NumberSetting
extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    @Override
    public void set(Double value) {
        double clamped = Math.max(this.min, Math.min(this.max, value));
        double snapped = (double)Math.round((clamped - this.min) / this.step) * this.step + this.min;
        super.set(BigDecimal.valueOf(snapped).setScale(this.getDecimals(), RoundingMode.HALF_UP).doubleValue());
    }

    public void setFromPercent(double percent) {
        this.set(this.min + (this.max - this.min) * percent);
    }

    public double getPercent() {
        return (this.get() - this.min) / (this.max - this.min);
    }

    public int getInt() {
        return (int)Math.round(this.get());
    }

    public float getFloat() {
        return this.get().floatValue();
    }

    public double getMin() {
        return this.min;
    }

    public double getMax() {
        return this.max;
    }

    public double getStep() {
        return this.step;
    }

    public int getDecimals() {
        return this.step >= 1.0 ? 0 : Math.max(0, BigDecimal.valueOf(this.step).stripTrailingZeros().scale());
    }

    public String getDisplayValue() {
        return String.format("%." + this.getDecimals() + "f", this.get());
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive((Number)this.get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            this.set(json.getAsDouble());
        }
    }
}
