package dev.ferroe.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.function.DoubleFunction;

public class SliderSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;
    private final String suffix;
    private DoubleFunction<String> labelFn;

    public SliderSetting(String name, String description, double defaultValue, double min, double max, double step) {
        this(name, description, defaultValue, min, max, step, "");
    }

    public SliderSetting(String name, String description, double defaultValue, double min, double max, double step, String suffix) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
    }

    public double getMin() { return min; }
    public double getMax() { return max; }
    public double getStep() { return step; }
    public String getSuffix() { return suffix; }
    public float getFloat() { return get().floatValue(); }
    public int getInt() { return (int) Math.round(get()); }
    public double getNormalized() { return (get() - min) / (max - min); }

    public void setNormalized(double t) {
        set(min + (max - min) * Math.clamp(t, 0.0, 1.0));
    }

    @Override
    public void set(Double newValue) {
        double snapped = Math.round(newValue / step) * step;
        snapped = Math.round(snapped * 1_000_000.0) / 1_000_000.0;
        super.set(Math.clamp(snapped, min, max));
    }

    public SliderSetting withLabel(DoubleFunction<String> labelFn) {
        this.labelFn = labelFn;
        return this;
    }

    public String formatValue() {
        if (labelFn != null) {
            return labelFn.apply(get());
        }
        double v = get();
        String s;
        if (step >= 1.0 && v == Math.floor(v)) {
            s = Long.toString((long) v);
        } else {
            s = String.valueOf(Math.round(v * 100.0) / 100.0);
            if (s.endsWith(".0")) {
                s = s.substring(0, s.length() - 2);
            }
        }
        return s + suffix;
    }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            set(element.getAsDouble());
        }
    }
}
