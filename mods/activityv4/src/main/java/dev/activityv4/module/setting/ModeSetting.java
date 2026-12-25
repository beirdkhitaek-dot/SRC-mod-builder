package dev.activityv4.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public class ModeSetting
extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String description, String defaultValue, String ... modes) {
        super(name, description, defaultValue);
        this.modes = List.of(modes);
        if (!this.modes.contains(defaultValue)) {
            throw new IllegalArgumentException("Default mode '" + defaultValue + "' is not one of " + String.valueOf(this.modes));
        }
    }

    public void cycle(int direction) {
        int index = this.modes.indexOf(this.get());
        this.set(this.modes.get(Math.floorMod(index + direction, this.modes.size())));
    }

    public boolean isSelected(String mode) {
        return this.get().equalsIgnoreCase(mode);
    }

    public List<String> getModes() {
        return this.modes;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive()) {
            String mode = json.getAsString();
            for (String knownMode : this.modes) {
                if (!knownMode.equalsIgnoreCase(mode)) continue;
                this.set(knownMode);
            }
        }
    }
}
