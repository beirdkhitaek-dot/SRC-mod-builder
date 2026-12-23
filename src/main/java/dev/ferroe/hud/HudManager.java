package dev.ferroe.hud;

import com.google.gson.JsonObject;
import dev.ferroe.hud.components.CoordinatesHud;
import dev.ferroe.hud.components.ArrayListHud;
import dev.ferroe.hud.components.KeybindsHud;
import dev.ferroe.hud.components.RegionMapHud;
import dev.ferroe.hud.components.SpotifyHud;
import dev.ferroe.hud.components.StaffListHud;
import dev.ferroe.hud.components.StatChipHud;
import dev.ferroe.hud.components.TargetHud;
import dev.ferroe.hud.components.WatermarkHud;
import dev.ferroe.hud.components.WeatherHud;
import dev.ferroe.module.modules.render.TargetHudModule;
import dev.ferroe.module.modules.client.SpotifyHudModule;
import dev.ferroe.spotify.SpotifyService;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.client.HudModule;
import dev.ferroe.hud.NotificationManager;
import dev.ferroe.util.PingTracker;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.ThemeManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public class HudManager {
    private final List<HudComponent> components = new ArrayList<>();
    private final HudModule hudModule;

    public HudManager(ModuleManager modules, ThemeManager themes, NotificationManager notifications, SpotifyService spotify) {
        HudModule hud = modules.hud;
        this.hudModule = hud;
        SpotifyHudModule spotifyHud = modules.spotifyHud;
        TargetHudModule targetHud = modules.targetHud;
        components.add(new WatermarkHud(themes, () -> hud.isEnabled() && hud.watermark.get()));
        components.add(new ArrayListHud(modules, hud, themes, () -> hud.isEnabled() && hud.arrayList.get()));
        components.add(new StatChipHud("fps", themes, "FPS", () -> Integer.toString(Minecraft.getInstance().getFps()),
                0.095F, 0.012F, () -> hud.isEnabled() && hud.fps.get()));
        components.add(new StatChipHud("ping", themes, "PING", HudManager::pingText,
                0.155F, 0.012F, () -> hud.isEnabled() && hud.ping.get()));
        components.add(new CoordinatesHud(themes, () -> hud.isEnabled() && hud.coordinates.get()));
        components.add(new WeatherHud(modules.weatherNotifier, themes));
        components.add(new KeybindsHud(modules, themes, () -> hud.isEnabled() && hud.keybinds.get()));
        components.add(new RegionMapHud(modules.regionMap, themes));
        components.add(new StaffListHud(modules.staffList, themes));
        components.add(new SpotifyHud(spotifyHud, spotify, themes));
        components.add(new TargetHud(targetHud, themes));
        components.add(notifications);
    }

    private static String pingText() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return "0";
        }
        int tracked = PingTracker.get();
        if (tracked > 0) {
            return Integer.toString(tracked);
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        if (info != null && info.getLatency() > 0) {
            return Integer.toString(info.getLatency());
        }
        return "0";
    }

    public List<HudComponent> getComponents() {
        return components;
    }

    /** Keep Spotify (and similar bottom HUDs) clear of the vanilla hotbar. */
    private static final float HOTBAR_CLEARANCE = 48.0F;

    /** Global multiplier applied on top of each element's own scale. */
    public float globalScale() {
        return hudModule.scale.getFloat();
    }

    public List<Placement> layout(NVGRenderer vg, float uiWidth, float uiHeight, boolean includeHidden) {
        List<Placement> placements = new ArrayList<>();
        float global = globalScale();
        for (HudComponent component : components) {
            if (includeHidden || component.visible()) {
                float scale = component.getScale() * global;
                float w = component.measureWidth(vg) * scale;
                float h = component.measureHeight(vg) * scale;
                float x = component.getFx() * (uiWidth - w);
                float y = component.getFy() * (uiHeight - h);
                if ("spotify".equals(component.getId())) {
                    float maxY = Math.max(0.0F, uiHeight - h - HOTBAR_CLEARANCE);
                    if (y > maxY) {
                        y = maxY;
                    }
                }
                placements.add(new Placement(component, x, y, w, h));
            }
        }
        return placements;
    }

    public void render(NVGRenderer vg, float uiWidth, float uiHeight) {
        for (Placement p : layout(vg, uiWidth, uiHeight, false)) {
            renderPlacement(vg, p);
        }
    }

    public void renderPlacement(NVGRenderer vg, Placement p) {
        float scale = p.component().getScale() * globalScale();
        vg.save();
        vg.translate(Math.round(p.x()), Math.round(p.y()));
        vg.scale(scale);
        p.component().render(vg, 0.0F, 0.0F, p.w() / scale, p.h() / scale);
        vg.restore();
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        for (HudComponent component : components) {
            JsonObject entry = new JsonObject();
            entry.addProperty("fx", component.getFx());
            entry.addProperty("fy", component.getFy());
            entry.addProperty("scale", component.getScale());
            json.add(component.getId(), entry);
        }
        return json;
    }

    public void fromJson(JsonObject json) {
        for (HudComponent component : components) {
            JsonObject entry = json.getAsJsonObject(component.getId());
            if (entry == null) {
                entry = migrateLegacyEntry(json, component.getId());
            }
            if (entry != null && entry.has("fx") && entry.has("fy")) {
                component.setPosition(entry.get("fx").getAsFloat(), entry.get("fy").getAsFloat());
                if (entry.has("scale")) {
                    component.setScale(entry.get("scale").getAsFloat());
                }
            }
        }
    }

    private static JsonObject migrateLegacyEntry(JsonObject json, String id) {
        if ("fps".equals(id)) {
            JsonObject legacy = json.getAsJsonObject("info");
            if (legacy == null) {
                legacy = json.getAsJsonObject("fps");
            }
            return legacy;
        }
        if ("ping".equals(id)) {
            JsonObject legacy = json.getAsJsonObject("info");
            if (legacy != null) {
                JsonObject shifted = new JsonObject();
                shifted.addProperty("fx", Math.min(1.0F, legacy.get("fx").getAsFloat() + 0.06F));
                shifted.addProperty("fy", legacy.get("fy").getAsFloat());
                if (legacy.has("scale")) {
                    shifted.addProperty("scale", legacy.get("scale").getAsFloat());
                }
                return shifted;
            }
        }
        if ("coords".equals(id)) {
            JsonObject legacy = json.getAsJsonObject("info");
            if (legacy != null) {
                JsonObject shifted = new JsonObject();
                shifted.addProperty("fx", legacy.get("fx").getAsFloat());
                shifted.addProperty("fy", Math.min(1.0F, legacy.get("fy").getAsFloat() + 0.026F));
                if (legacy.has("scale")) {
                    shifted.addProperty("scale", legacy.get("scale").getAsFloat());
                }
                return shifted;
            }
        }
        return null;
    }

    public record Placement(HudComponent component, float x, float y, float w, float h) {
        public boolean contains(float px, float py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }
}
