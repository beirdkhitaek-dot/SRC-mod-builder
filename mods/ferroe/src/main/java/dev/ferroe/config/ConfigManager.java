package dev.ferroe.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.settings.Setting;
import dev.ferroe.theme.ThemeManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * In-memory config with local file persistence through {@link ConfigStore}.
 */
public class ConfigManager {
    private final ModuleManager modules;
    private final ThemeManager themes;
    private final Map<String, Section> sections = new LinkedHashMap<>();
    private JsonObject memoryState;
    private int espPaletteVersion;

    public ConfigManager(ModuleManager modules, ThemeManager themes) {
        this.modules = modules;
        this.themes = themes;
    }

    public void addSection(String key, Supplier<JsonElement> save, Consumer<JsonElement> load) {
        this.sections.put(key, new Section(save, load));
    }

    public JsonObject captureState() {
        JsonObject root = new JsonObject();
        root.add("theme", this.themes.toJson());
        JsonObject moduleJson = new JsonObject();

        for (Module module : this.modules.all()) {
            JsonObject m = new JsonObject();
            m.addProperty("enabled", module instanceof ClickGuiModule ? false : module.isEnabled());
            m.add("keybind", module.getKeybind().toJson());
            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.getSettings()) {
                settings.add(setting.getName(), setting.toJson());
            }
            m.add("settings", settings);
            moduleJson.add(module.getName() + "@" + module.getCategory().name(), m);
        }

        root.add("modules", moduleJson);
        root.addProperty("espPaletteVersion", this.espPaletteVersion);
        for (Map.Entry<String, Section> entry : this.sections.entrySet()) {
            root.add(entry.getKey(), entry.getValue().save().get());
        }
        return root;
    }

    /**
     * Restore module settings/keybinds to defaults and disable every module except
     * ClickGUI. Does not touch saved config slots or license persistence.
     */
    public void resetToDefaults() {
        for (Module module : this.modules.all()) {
            for (Setting<?> setting : module.getSettings()) {
                setting.reset();
            }
            module.getKeybind().reset();
            if (!(module instanceof ClickGuiModule) && module.isEnabled()) {
                module.setEnabled(false);
            }
        }
        this.themes.selectByName("Ferroe");
        if (this.modules.storageEsp != null) {
            this.modules.storageEsp.applyPaletteColors();
        }
        if (this.modules.blockEsp != null) {
            this.modules.blockEsp.applyPaletteColors();
        }
        this.espPaletteVersion = dev.ferroe.util.EspBlockColors.PALETTE_VERSION;
    }

    public void applyState(JsonObject root) {
        if (root == null) {
            return;
        }
        this.espPaletteVersion = root.has("espPaletteVersion") ? root.get("espPaletteVersion").getAsInt() : 0;
        if (root.has("theme") && root.get("theme").isJsonObject()) {
            this.themes.fromJson(root.getAsJsonObject("theme"));
        }
        if (root.has("modules") && root.get("modules").isJsonObject()) {
            JsonObject moduleJson = root.getAsJsonObject("modules");
            for (Module module : this.modules.all()) {
                JsonObject m = moduleJson.getAsJsonObject(module.getName() + "@" + module.getCategory().name());
                // Inv Totem was renamed to Auto Inv Totem — keep old saves working.
                if (m == null && module instanceof dev.ferroe.module.modules.combat.AutoInventoryTotemModule) {
                    m = moduleJson.getAsJsonObject("Inv Totem@COMBAT");
                }
                if (m == null) {
                    continue;
                }
                if (m.has("enabled") && !(module instanceof ClickGuiModule)
                        && m.get("enabled").getAsBoolean() != module.isEnabled()) {
                    module.setEnabled(m.get("enabled").getAsBoolean());
                }
                if (m.has("keybind")) {
                    module.getKeybind().fromJson(m.get("keybind"));
                }
                JsonObject settings = m.getAsJsonObject("settings");
                if (settings != null) {
                    for (Setting<?> setting : module.getSettings()) {
                        if (settings.has(setting.getName())) {
                            setting.fromJson(settings.get(setting.getName()));
                        }
                    }
                }
            }
            if (this.modules.storageEsp != null) {
                this.modules.storageEsp.migrateLegacyColors();
            }
            if (this.modules.blockEsp != null) {
                this.modules.blockEsp.migrateLegacyColors();
            }
            if (this.espPaletteVersion < dev.ferroe.util.EspBlockColors.PALETTE_VERSION) {
                this.applyEspPaletteColors();
                this.espPaletteVersion = dev.ferroe.util.EspBlockColors.PALETTE_VERSION;
            }
            if (this.modules.mobEsp != null) {
                this.modules.mobEsp.migrateLegacyDefaults();
            }
            if (this.modules.nameProtect != null) {
                this.modules.nameProtect.migrateLegacyDefaults();
            }
            if (this.modules.skinProtect != null) {
                this.modules.skinProtect.migrateLegacyDefaults();
            }
        }
        for (Map.Entry<String, Section> entry : this.sections.entrySet()) {
            if (root.has(entry.getKey()) && root.get(entry.getKey()).isJsonObject()) {
                entry.getValue().load().accept(root.getAsJsonObject(entry.getKey()));
            }
        }
    }

    private void applyEspPaletteColors() {
        if (this.modules.storageEsp != null) {
            this.modules.storageEsp.applyPaletteColors();
        }
        if (this.modules.blockEsp != null) {
            this.modules.blockEsp.applyPaletteColors();
        }
    }

    /** Merge only keys present in {@code incoming} into a copy of the current state. */
    public JsonObject mergeState(JsonObject incoming) {
        if (incoming == null) {
            return this.captureState();
        }
        JsonObject merged = this.captureState();
        if (incoming.has("theme") && incoming.get("theme").isJsonObject()) {
            merged.add("theme", incoming.getAsJsonObject("theme").deepCopy());
        }
        if (incoming.has("modules") && incoming.get("modules").isJsonObject()) {
            JsonObject currentModules = merged.has("modules") && merged.get("modules").isJsonObject()
                    ? merged.getAsJsonObject("modules")
                    : new JsonObject();
            JsonObject incomingModules = incoming.getAsJsonObject("modules");
            for (Map.Entry<String, JsonElement> entry : incomingModules.entrySet()) {
                currentModules.add(entry.getKey(), entry.getValue().deepCopy());
            }
            merged.add("modules", currentModules);
        }
        for (Map.Entry<String, Section> entry : this.sections.entrySet()) {
            String key = entry.getKey();
            if (incoming.has(key) && incoming.get(key).isJsonObject()) {
                merged.add(key, incoming.getAsJsonObject(key).deepCopy());
            }
        }
        return merged;
    }

    public int countModules(JsonObject state) {
        if (state == null || !state.has("modules") || !state.get("modules").isJsonObject()) {
            return 0;
        }
        return state.getAsJsonObject("modules").entrySet().size();
    }

    public synchronized void save() {
        this.memoryState = this.captureState();
        ConfigStore store = ConfigStore.current();
        if (store != null) {
            store.persist();
        }
    }

    public synchronized void load() {
        // Saved state is applied by ConfigStore.loadAll(); keep method for callers.
        if (this.memoryState != null) {
            this.applyState(this.memoryState);
        }
    }

    void rememberAutosave(JsonObject state) {
        this.memoryState = state;
    }

    JsonObject autosaveOrCapture() {
        return this.memoryState != null ? this.memoryState : this.captureState();
    }

    static JsonObject parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static record Section(Supplier<JsonElement> save, Consumer<JsonElement> load) {
    }
}
