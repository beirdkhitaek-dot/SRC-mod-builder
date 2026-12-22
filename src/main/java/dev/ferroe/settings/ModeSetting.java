package dev.ferroe.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Arrays;
import java.util.List;

public class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String description, String defaultValue, String... modes) {
        super(name, description, defaultValue);
        this.modes = List.copyOf(Arrays.asList(modes));
        if (this.modes.isEmpty()) {
            throw new IllegalArgumentException("ModeSetting '" + name + "' requires at least one mode");
        }
        if (!this.modes.contains(defaultValue)) {
            throw new IllegalArgumentException("Default mode '" + defaultValue + "' not in modes for " + name);
        }
    }

    public List<String> getModes() { return modes; }
    public boolean is(String mode) { return get().equals(mode); }

    public void cycle() {
        if (modes.size() <= 1) {
            return;
        }
        int idx = modes.indexOf(get());
        if (idx < 0) {
            set(modes.get(0));
            return;
        }
        set(modes.get((idx + 1) % modes.size()));
    }

    public void cycleBackward() {
        if (modes.size() <= 1) {
            return;
        }
        int idx = modes.indexOf(get());
        if (idx < 0) {
            set(modes.get(modes.size() - 1));
            return;
        }
        set(modes.get((idx - 1 + modes.size()) % modes.size()));
    }

    @Override
    public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override
    public void fromJson(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return;
        }
        String raw = normalizeMode(element.getAsString());
        for (String mode : modes) {
            if (normalizeMode(mode).equalsIgnoreCase(raw)) {
                value = mode;
                return;
            }
        }
    }

    private static String normalizeMode(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('×', 'x').replace('X', 'x').trim();
    }
}
