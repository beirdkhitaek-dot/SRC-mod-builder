package dev.ferroe.theme;

import com.google.gson.JsonObject;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.Setting;
import java.util.List;

public class SoundSettings {
    public final BooleanSetting uiSounds = new BooleanSetting("UI Sounds", "Play sounds in the ClickGUI", true);

    public List<Setting<?>> all() {
        return List.of(uiSounds);
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.add(uiSounds.getName(), uiSounds.toJson());
        return json;
    }

    public void fromJson(JsonObject json) {
        if (json != null && json.has(uiSounds.getName())) {
            uiSounds.fromJson(json.get(uiSounds.getName()));
        }
    }
}
