package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;

public final class DecimalOption
extends ConfigOption<Double, DecimalOption> {
    public final double minimum;
    public final double maximum;
    private double sliderMinimum;
    private double sliderMaximum;
    private int decimalPlaces = 2;

    public DecimalOption(String optionKey, String optionDescription, double initialValue, double lowerBound, double upperBound) {
        super(optionKey, optionDescription, Math.max(lowerBound, Math.min(upperBound, initialValue)));
        this.minimum = lowerBound;
        this.maximum = upperBound;
        this.sliderMinimum = lowerBound;
        this.sliderMaximum = upperBound;
    }

    public DecimalOption sliderRange(double sliderLow, double sliderHigh) {
        this.sliderMinimum = Math.max(this.minimum, sliderLow);
        this.sliderMaximum = Math.min(this.maximum, sliderHigh);
        return this;
    }

    public DecimalOption decimals(int places) {
        this.decimalPlaces = Math.max(0, Math.min(6, places));
        return this;
    }

    public double getSliderMinimum() {
        return this.sliderMinimum;
    }

    public double getSliderMaximum() {
        return this.sliderMaximum;
    }

    public int getDecimalPlaces() {
        return this.decimalPlaces;
    }

    public double doubleValue() {
        return this.currentValue;
    }

    @Override
    protected Double sanitize(Double candidate) {
        if (candidate == null || candidate.isNaN() || candidate.isInfinite()) {
            return null;
        }
        return this.minimum == 0.0 && this.maximum == 0.0 ? candidate : Math.max(this.minimum, Math.min(this.maximum, candidate));
    }

    @Override
    public String displayValue() {
        int places = this.decimalPlaces;
        return String.format(Locale.ROOT, "%." + places + "f", this.currentValue);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive((Number)this.currentValue);
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            this.setSilently(element.getAsDouble());
        }
    }
}
