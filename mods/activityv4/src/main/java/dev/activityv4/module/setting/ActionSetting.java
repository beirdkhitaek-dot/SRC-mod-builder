package dev.activityv4.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public class ActionSetting
extends Setting<String> {
    private final Supplier<String> label;
    private final Runnable action;

    public ActionSetting(String name, String description, Supplier<String> label, Runnable action) {
        super(name, description, "");
        this.label = label;
        this.action = action;
    }

    public ActionSetting(String name, String description, String label, Runnable action) {
        this(name, description, () -> label, action);
    }

    public void run() {
        this.action.run();
    }

    @Override
    public String get() {
        return this.label.get();
    }

    @Override
    public JsonElement toJson() {
        return JsonNull.INSTANCE;
    }

    @Override
    public void fromJson(JsonElement json) {
    }
}
