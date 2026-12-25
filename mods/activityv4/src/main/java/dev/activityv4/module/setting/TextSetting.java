package dev.activityv4.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public class TextSetting
extends Setting<String> {
    public static final int MAX_LENGTH = 256;

    public TextSetting(String name, String description, String defaultValue) {
        super(name, description, defaultValue);
    }

    @Override
    public void set(String value) {
        super.set(value.length() > 256 ? value.substring(0, 256) : value);
    }

    public List<String> asList() {
        ArrayList<String> items = new ArrayList<String>();
        for (String part : this.get().split(",")) {
            String item = part.trim().toLowerCase(Locale.ROOT);
            if (item.isEmpty()) continue;
            items.add(item);
        }
        return items;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(this.get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive()) {
            this.set(json.getAsString());
        }
    }
}
