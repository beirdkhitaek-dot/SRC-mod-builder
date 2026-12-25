package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;

public final class ChoiceOption<E extends Enum<E>>
extends ConfigOption<E, ChoiceOption<E>> {
    private final E[] choices;

    public ChoiceOption(String optionKey, String optionDescription, E initialChoice) {
        super(optionKey, optionDescription, initialChoice);
        this.choices = initialChoice.getDeclaringClass().getEnumConstants();
    }

    public E[] getChoices() {
        return this.choices.clone();
    }

    public void cycle(boolean forward) {
        int nextOrdinal = ((Enum)this.currentValue).ordinal() + (forward ? 1 : -1);
        this.set(this.choices[(nextOrdinal + this.choices.length) % this.choices.length]);
    }

    @Override
    protected E sanitize(E choice) {
        return choice;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(((Enum)this.currentValue).name());
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonPrimitive()) {
            String savedName = element.getAsString();
            for (E choice : this.choices) {
                if (!((Enum)choice).name().equalsIgnoreCase(savedName) && !((Enum)choice).toString().toLowerCase(Locale.ROOT).equals(savedName.toLowerCase(Locale.ROOT))) continue;
                this.setSilently(choice);
                return;
            }
        }
    }

    @Override
    public String displayValue() {
        return ((Enum)this.currentValue).toString();
    }
}
