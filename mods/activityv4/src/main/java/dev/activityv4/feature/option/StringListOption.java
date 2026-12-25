package dev.activityv4.feature.option;

import java.util.Collection;

public final class StringListOption
extends ListOption<String, StringListOption> {
    public StringListOption(String optionKey, String optionDescription, Collection<String> defaultStrings) {
        super(optionKey, optionDescription, defaultStrings);
    }

    @Override
    protected String encodeEntry(String text) {
        return text;
    }

    @Override
    protected String decodeEntry(String stored) {
        return stored;
    }
}
