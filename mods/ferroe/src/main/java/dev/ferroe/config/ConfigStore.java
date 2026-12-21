package dev.ferroe.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Map;
import net.minecraft.client.Minecraft;

/**
 * Five named config slots held in memory and stored in a local file.
 */
public class ConfigStore {
    public static final int SLOT_COUNT = 5;
    public static final int CONFIG_VERSION = 1;
    public static final String FORMAT = "ferroe-config";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    public static volatile boolean applying;
    private static volatile ConfigStore CURRENT;

    private final ConfigManager config;
    private final Slot[] slots = new Slot[5];
    private int active = -1;

    public ConfigStore(ConfigManager config) {
        this.config = config;
        CURRENT = this;
        for (int i = 0; i < 5; ++i) {
            this.slots[i] = new Slot(i);
        }
    }

    static ConfigStore current() {
        return CURRENT;
    }

    public static String defaultName(int index) {
        return "Config " + (index + 1);
    }

    public Slot slot(int index) {
        return this.slots[index];
    }

    public Slot[] slots() {
        return this.slots;
    }

    public int activeIndex() {
        return this.active;
    }

    /**
     * Slot used when importing without an explicit slot:
     * first empty slot, else the active slot, else slot 0.
     */
    public int pickImportSlot() {
        for (int i = 0; i < SLOT_COUNT; ++i) {
            if (!this.slots[i].filled) {
                return i;
            }
        }
        if (this.active >= 0 && this.active < SLOT_COUNT) {
            return this.active;
        }
        return 0;
    }

    /** Kept for UI compatibility — no on-disk directory. */
    public java.nio.file.Path directory() {
        return java.nio.file.Path.of("");
    }

    public void loadAll() {
        migrateLegacyLocalBackup();
        String localRaw = readLocalBackup();
        JsonObject local = ConfigManager.parseObject(localRaw);

        if (isConfigBlob(local) || hasContent(local)) {
            applyBlob(local);
            return;
        }

        for (int i = 0; i < 5; ++i) {
            this.slots[i].filled = false;
            this.slots[i].state = null;
            this.slots[i].savedAt = 0L;
            this.slots[i].name = defaultName(i);
        }
        this.active = -1;

        // One-time migration from old ferroe-configs/slotN.json only.
        if (migrateLegacyDiskSlotsOnce()) {
            persist();
        } else {
            writeLocalBackup(GSON.toJson(toBlob()));
        }
    }

    public boolean save(int i) {
        Slot slot = this.slots[i];
        slot.state = this.config.captureState().deepCopy();
        slot.savedAt = System.currentTimeMillis();
        slot.filled = true;
        if (slot.name == null || slot.name.isBlank()) {
            slot.name = defaultName(i);
        }
        this.config.rememberAutosave(slot.state.deepCopy());
        return persist();
    }

    public boolean activate(int i) {
        Slot slot = this.slots[i];
        if (!slot.filled || slot.state == null) {
            return false;
        }
        applying = true;
        try {
            this.config.applyState(slot.state.deepCopy());
            this.config.rememberAutosave(slot.state.deepCopy());
        } finally {
            applying = false;
        }
        this.active = i;
        return persist();
    }

    /**
     * Live defaults only — disables modules and restores settings without writing
     * slots or clearing them.
     */
    public void resetRuntimeOnly() {
        applying = true;
        try {
            this.config.resetToDefaults();
        } finally {
            applying = false;
        }
    }

    public boolean delete(int i) {
        Slot slot = this.slots[i];
        slot.filled = false;
        slot.state = null;
        slot.savedAt = 0L;
        slot.name = defaultName(i);
        if (this.active == i) {
            this.active = -1;
        }
        return persist();
    }

    public boolean rename(int i, String name) {
        Slot slot = this.slots[i];
        String clean = sanitizeName(name);
        if (clean.isEmpty()) {
            clean = defaultName(i);
        }
        slot.name = clean;
        return !slot.filled || persist();
    }

    public String export(int i) {
        Slot slot = this.slots[i];
        if (!slot.filled || slot.state == null) {
            return null;
        }
        return GSON.toJson(slotEnvelope(slot));
    }

    public ImportResult importInto(int i, String raw) {
        return mergeImport(raw);
    }

    /**
     * Merge imported module settings into the current config (active slot + autosave).
     * Does not create or overwrite a named slot — only patches modules present in the import.
     */
    public ImportResult mergeImport(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ImportResult(false, "Enter config JSON");
        }
        return mergeJsonInto(raw.trim());
    }

    private ImportResult mergeJsonInto(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ImportResult(false, "Clipboard is empty");
        }
        JsonObject parsed;
        try {
            parsed = JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception e) {
            return new ImportResult(false, "Not valid config JSON");
        }
        if (parsed.has("version") && parsed.get("version").isJsonPrimitive()
                && parsed.get("version").getAsInt() > CONFIG_VERSION) {
            return new ImportResult(false, "Config is from a newer client");
        }
        JsonObject incoming = extractState(parsed);
        if (incoming == null) {
            return new ImportResult(false, "No config data found");
        }
        int moduleCount = this.config.countModules(incoming);
        if (moduleCount == 0) {
            return new ImportResult(false, "No module settings in import");
        }
        JsonObject merged = this.config.mergeState(incoming);
        applying = true;
        try {
            this.config.applyState(merged);
        } finally {
            applying = false;
        }
        this.config.rememberAutosave(merged.deepCopy());
        if (this.active >= 0 && this.active < SLOT_COUNT && this.slots[this.active].filled) {
            this.slots[this.active].state = merged.deepCopy();
            this.slots[this.active].savedAt = System.currentTimeMillis();
        }
        persist();
        return new ImportResult(true, "Merged " + moduleCount + " module" + (moduleCount == 1 ? "" : "s"));
    }

    boolean persist() {
        writeLocalBackup(GSON.toJson(toBlob()));
        return true;
    }

    /**
     * Machine-wide store, deliberately outside any Minecraft directory.
     */
    private static java.nio.file.Path localBackupPath() {
        try {
            java.nio.file.Path base = sharedDataDir();
            return base == null ? null : base.resolve("config.json");
        } catch (Throwable t) {
            return null;
        }
    }

    private static java.nio.file.Path sharedDataDir() {
        try {
            String appData = System.getenv("APPDATA");
            if (appData != null && !appData.isBlank()) {
                return java.nio.file.Path.of(appData, "Ferroe");
            }
            // Non-Windows fallback, and a safety net if APPDATA is unset.
            String home = System.getProperty("user.home");
            if (home == null || home.isBlank()) {
                return null;
            }
            return java.nio.file.Path.of(home, ".ferroe");
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Old per-instance location. Only read once, to carry an existing config
     * over the first time this build runs in a given instance.
     */
    private static java.nio.file.Path legacyLocalBackupPath() {
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.gameDirectory == null) return null;
            return mc.gameDirectory.toPath().resolve("config").resolve("ferroe-license-config.json");
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Move an instance-local config into the shared store. Runs only when the
     * shared store has nothing yet, so it can never clobber a newer config.
     */
    private static void migrateLegacyLocalBackup() {
        try {
            java.nio.file.Path shared = localBackupPath();
            java.nio.file.Path legacy = legacyLocalBackupPath();
            if (shared == null || legacy == null) return;
            if (java.nio.file.Files.isRegularFile(shared)) return;
            if (!java.nio.file.Files.isRegularFile(legacy)) return;
            String raw = java.nio.file.Files.readString(legacy);
            if (raw == null || raw.isBlank()) return;
            java.nio.file.Files.createDirectories(shared.getParent());
            java.nio.file.Files.writeString(shared, raw);
        } catch (Exception ignored) {
        }
    }

    private static void writeLocalBackup(String payload) {
        java.nio.file.Path path = localBackupPath();
        if (path == null || payload == null) return;
        try {
            java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.writeString(path, payload);
        } catch (Exception ignored) {
        }
    }

    private static String readLocalBackup() {
        java.nio.file.Path path = localBackupPath();
        if (path == null || !java.nio.file.Files.isRegularFile(path)) return null;
        try {
            return java.nio.file.Files.readString(path);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasContent(JsonObject blob) {
        if (blob == null) {
            return false;
        }
        if (blob.has("autosave") && blob.get("autosave").isJsonObject()) {
            JsonObject autosave = blob.getAsJsonObject("autosave");
            if (autosave.has("modules") && autosave.get("modules").isJsonObject()
                    && !autosave.getAsJsonObject("modules").entrySet().isEmpty()) {
                return true;
            }
        }
        if (!blob.has("slots") || !blob.get("slots").isJsonArray()) {
            return false;
        }
        JsonArray arr = blob.getAsJsonArray("slots");
        for (int i = 0; i < arr.size(); ++i) {
            if (!arr.get(i).isJsonObject()) continue;
            JsonObject entry = arr.get(i).getAsJsonObject();
            if (entry.has("state") && entry.get("state").isJsonObject()) {
                return true;
            }
        }
        return false;
    }

    /** One-time import from {@code config/ferroe-configs/slotN.json}. */
    private boolean migrateLegacyDiskSlotsOnce() {
        java.nio.file.Path dir;
        java.nio.file.Path marker;
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.gameDirectory == null) {
                return false;
            }
            dir = mc.gameDirectory.toPath().resolve("config").resolve("ferroe-configs");
            marker = dir.resolve(".migrated-to-license");
        } catch (Throwable t) {
            return false;
        }
        if (!java.nio.file.Files.isDirectory(dir)) {
            return false;
        }
        if (java.nio.file.Files.isRegularFile(marker)) {
            return false;
        }
        boolean any = migrateLegacyDiskSlots();
        try {
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.writeString(marker, "1");
        } catch (Exception ignored) {
        }
        return any;
    }

    private boolean migrateLegacyDiskSlots() {
        java.nio.file.Path dir;
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.gameDirectory == null) {
                return false;
            }
            dir = mc.gameDirectory.toPath().resolve("config").resolve("ferroe-configs");
        } catch (Throwable t) {
            return false;
        }
        if (!java.nio.file.Files.isDirectory(dir)) {
            return false;
        }
        boolean any = false;
        for (int i = 0; i < 5; ++i) {
            java.nio.file.Path file = dir.resolve("slot" + (i + 1) + ".json");
            if (!java.nio.file.Files.isRegularFile(file)) {
                continue;
            }
            try {
                String raw = java.nio.file.Files.readString(file);
                ImportResult result = importIntoWithoutPersist(i, raw);
                if (result.ok()) {
                    any = true;
                }
            } catch (Exception ignored) {
            }
        }
        return any;
    }

    private ImportResult importIntoWithoutPersist(int i, String raw) {
        if (raw == null || raw.isBlank()) {
            return new ImportResult(false, "empty");
        }
        JsonObject parsed;
        try {
            parsed = JsonParser.parseString(raw.trim()).getAsJsonObject();
        } catch (Exception e) {
            return new ImportResult(false, "bad json");
        }
        JsonObject state = extractState(parsed);
        if (state == null) {
            return new ImportResult(false, "no state");
        }
        Slot slot = this.slots[i];
        slot.name = parsed.has("name") && !parsed.get("name").getAsString().isBlank()
                ? sanitizeName(parsed.get("name").getAsString())
                : defaultName(i);
        slot.savedAt = parsed.has("savedAt") ? parsed.get("savedAt").getAsLong() : System.currentTimeMillis();
        slot.state = state.deepCopy();
        slot.filled = true;
        return new ImportResult(true, slot.name);
    }

    private static boolean isConfigBlob(JsonObject o) {
        if (o == null || !o.has("format") || !o.get("format").isJsonPrimitive()) {
            return false;
        }
        String format = o.get("format").getAsString();
        return FORMAT.equals(format) || "ferroe-license-config".equals(format);
    }

    private void applyBlob(JsonObject blob) {
        JsonArray arr = blob.has("slots") && blob.get("slots").isJsonArray()
                ? blob.getAsJsonArray("slots") : new JsonArray();
        for (int i = 0; i < 5; ++i) {
            Slot slot = this.slots[i];
            JsonObject entry = i < arr.size() && arr.get(i).isJsonObject()
                    ? arr.get(i).getAsJsonObject() : null;
            if (entry == null || !entry.has("state") || !entry.get("state").isJsonObject()) {
                slot.filled = false;
                slot.state = null;
                slot.savedAt = 0L;
                slot.name = defaultName(i);
                continue;
            }
            slot.filled = true;
            slot.state = entry.getAsJsonObject("state").deepCopy();
            slot.name = entry.has("name") && !entry.get("name").getAsString().isBlank()
                    ? entry.get("name").getAsString() : defaultName(i);
            slot.savedAt = entry.has("savedAt") ? entry.get("savedAt").getAsLong() : 0L;
        }
        this.active = blob.has("active") ? blob.get("active").getAsInt() : -1;
        if (this.active < 0 || this.active >= 5 || !this.slots[this.active].filled) {
            this.active = -1;
        }

        // Prefer last-loaded slot on startup. Fall back to autosave (modules off).
        if (this.active >= 0) {
            applyActiveSlotState();
        } else if (blob.has("autosave") && blob.get("autosave").isJsonObject()) {
            JsonObject autosave = blob.getAsJsonObject("autosave").deepCopy();
            disableAllModulesInState(autosave);
            this.config.rememberAutosave(autosave.deepCopy());
            applying = true;
            try {
                this.config.applyState(autosave);
            } finally {
                applying = false;
            }
        }
    }

    /** Apply the active slot's saved module state (used on boot + after Load). */
    private void applyActiveSlotState() {
        if (this.active < 0 || this.active >= 5) {
            return;
        }
        Slot slot = this.slots[this.active];
        if (!slot.filled || slot.state == null) {
            return;
        }
        applying = true;
        try {
            this.config.applyState(slot.state.deepCopy());
            this.config.rememberAutosave(slot.state.deepCopy());
        } finally {
            applying = false;
        }
    }

    /** Force every module {@code enabled=false} in a captured state blob. */
    private static void disableAllModulesInState(JsonObject root) {
        if (root == null || !root.has("modules") || !root.get("modules").isJsonObject()) {
            return;
        }
        JsonObject modules = root.getAsJsonObject("modules");
        for (Map.Entry<String, JsonElement> e : modules.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            e.getValue().getAsJsonObject().addProperty("enabled", false);
        }
    }

    private JsonObject toBlob() {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("version", 1);
        root.addProperty("active", this.active);
        root.addProperty("updatedAt", System.currentTimeMillis());
        root.add("autosave", this.config.autosaveOrCapture());
        JsonArray slots = new JsonArray();
        for (Slot slot : this.slots) {
            if (!slot.filled || slot.state == null) {
                slots.add(new JsonObject());
            } else {
                slots.add(slotEnvelope(slot));
            }
        }
        root.add("slots", slots);
        return root;
    }

    private static JsonObject slotEnvelope(Slot slot) {
        JsonObject file = new JsonObject();
        file.addProperty("format", FORMAT);
        file.addProperty("version", CONFIG_VERSION);
        file.addProperty("name", slot.name);
        file.addProperty("savedAt", slot.savedAt);
        file.addProperty("client", "1.0.0");
        file.add("state", slot.state.deepCopy());
        return file;
    }

    private static JsonObject extractState(JsonObject file) {
        if (file == null) {
            return null;
        }
        if (file.has("state") && file.get("state").isJsonObject()) {
            return file.getAsJsonObject("state");
        }
        return file.has("modules") && file.get("modules").isJsonObject() ? file : null;
    }

    private String sanitizeName(String name) {
        if (name == null) {
            return "";
        }
        String clean = name.replaceAll("[\\r\\n\\t]", " ").trim();
        return clean.length() > 24 ? clean.substring(0, 24) : clean;
    }

    public static final class Slot {
        private final int index;
        private String name;
        private boolean filled;
        private long savedAt;
        private JsonObject state;

        Slot(int index) {
            this.index = index;
            this.name = ConfigStore.defaultName(index);
        }

        public int index() {
            return this.index;
        }

        public String name() {
            return this.name;
        }

        public boolean filled() {
            return this.filled;
        }

        public long savedAt() {
            return this.savedAt;
        }
    }

    public static record ImportResult(boolean ok, String message) {
    }
}
