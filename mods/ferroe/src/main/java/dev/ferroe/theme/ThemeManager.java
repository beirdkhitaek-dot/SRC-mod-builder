package dev.ferroe.theme;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.List;

public class ThemeManager {
    private final List<Theme> themes = new ArrayList<>();
    private Theme current;

    public ThemeManager() {
        themes.add(new Theme("Ferroe", Colors.rgb(168, 85, 247), false));
        themes.add(new Theme("Amethyst", Colors.rgb(139, 92, 246), false));
        themes.add(new Theme("Midnight", Colors.rgb(91, 33, 182), false));
        themes.add(new Theme("Orchid", Colors.rgb(192, 132, 252), false));
        themes.add(new Theme("Lavender", Colors.rgb(165, 180, 252), false));
        themes.add(new RainbowTheme());
        current = themes.getFirst();
    }

    public Theme current() { return current; }
    public List<Theme> getThemes() { return themes; }

    public void select(Theme theme) {
        if (themes.contains(theme)) {
            current = theme;
        }
    }

    public void selectByName(String name) {
        if (name == null) {
            return;
        }
        for (Theme t : themes) {
            if (t.getName().equalsIgnoreCase(name)) {
                current = t;
                return;
            }
        }
    }

    /** Single editable custom theme used by Ferroe+ Accent setting. */
    public Theme ensureEditableCustom() {
        for (Theme t : themes) {
            if (t.isCustom() && "Custom".equals(t.getName())) {
                return t;
            }
        }
        Theme theme = new Theme("Custom", Colors.rgb(168, 85, 247), true);
        themes.add(theme);
        return theme;
    }

    public Theme addCustom(int accent) {
        Theme theme = new Theme("Custom " + (countCustoms() + 1), accent, true);
        themes.add(theme);
        return theme;
    }

    private int countCustoms() {
        int n = 0;
        for (Theme t : themes) {
            if (t.isCustom()) {
                n++;
            }
        }
        return n;
    }

    public void removeCustom(Theme theme) {
        if (theme.isCustom() && themes.remove(theme) && current == theme) {
            current = themes.getFirst();
        }
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("current", current.getName());
        JsonArray customs = new JsonArray();
        for (Theme t : themes) {
            if (t.isCustom()) {
                JsonObject entry = new JsonObject();
                entry.addProperty("name", t.getName());
                entry.addProperty("accent", t.accent());
                customs.add(entry);
            }
        }
        json.add("custom", customs);
        return json;
    }

    public void fromJson(JsonObject json) {
        if (json == null) {
            return;
        }
        themes.removeIf(Theme::isCustom);
        if (json.has("custom")) {
            for (JsonElement el : json.getAsJsonArray("custom")) {
                JsonObject entry = el.getAsJsonObject();
                themes.add(new Theme(entry.get("name").getAsString(), entry.get("accent").getAsInt(), true));
            }
        }
        if (json.has("current")) {
            String name = json.get("current").getAsString();
            for (Theme t : themes) {
                if (t.getName().equals(name)) {
                    current = t;
                    break;
                }
            }
        }
    }
}
