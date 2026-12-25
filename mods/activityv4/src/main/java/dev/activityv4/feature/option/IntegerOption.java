package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class IntegerOption
extends ConfigOption<Integer, IntegerOption> {
    public final int minimum;
    public final int maximum;
    private int sliderMinimum;
    private int sliderMaximum;

    public IntegerOption(String optionKey, String optionDescription, int initialValue, int lowerBound, int upperBound) {
        super(optionKey, optionDescription, Math.max(lowerBound, Math.min(upperBound, initialValue)));
        this.minimum = lowerBound;
        this.maximum = upperBound;
        this.sliderMinimum = lowerBound;
        this.sliderMaximum = upperBound;
        this.setSilently(this.get());
    }

    public IntegerOption sliderRange(int sliderLow, int sliderHigh) {
        this.sliderMinimum = Math.max(this.minimum, sliderLow);
        this.sliderMaximum = Math.min(this.maximum, sliderHigh);
        return this;
    }

    public int getSliderMinimum() {
        return this.sliderMinimum;
    }

    public int getSliderMaximum() {
        return this.sliderMaximum;
    }

    public int intValue() {
        return this.currentValue;
    }

    @Override
    protected Integer sanitize(Integer candidate) {
        if (candidate == null) {
            return null;
        }
        return this.minimum == 0 && this.maximum == 0 ? candidate : Math.max(this.minimum, Math.min(this.maximum, candidate));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive((Number)this.currentValue);
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            this.setSilently((int)Math.round(element.getAsDouble()));
        }
    }
}
