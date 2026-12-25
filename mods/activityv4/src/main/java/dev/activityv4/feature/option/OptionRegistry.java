package dev.activityv4.feature.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class OptionRegistry {
    private final List<OptionGroup> groupList = new ArrayList<OptionGroup>();

    public OptionGroup getOrCreateGroup(String title) {
        for (OptionGroup group : this.groupList) {
            if (!group.title.equals(title)) continue;
            return group;
        }
        OptionGroup newGroup = new OptionGroup(title);
        this.groupList.add(newGroup);
        return newGroup;
    }

    public OptionGroup createDetachedGroup(String title) {
        return new OptionGroup(title);
    }

    public void reorderGroups(String ... orderedTitles) {
        int insertIndex = 0;
        nextTitle: for (String title : orderedTitles) {
            for (int index = 0; index < this.groupList.size(); ++index) {
                if (!this.groupList.get(index).title.equals(title)) continue;
                this.groupList.add(insertIndex++, this.groupList.remove(index));
                continue nextTitle;
            }
        }
    }

    public OptionGroup generalGroup() {
        return this.getOrCreateGroup("General");
    }

    public List<OptionGroup> groups() {
        return Collections.unmodifiableList(this.groupList);
    }

    public ConfigOption<?, ?> findOption(String optionKey) {
        for (OptionGroup group : this.groupList) {
            for (ConfigOption<?, ?> option : group.options()) {
                if (!option.key.equals(optionKey)) continue;
                return option;
            }
        }
        return null;
    }

    public boolean isEmpty() {
        for (OptionGroup group : this.groupList) {
            if (group.options().isEmpty()) continue;
            return false;
        }
        return true;
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        for (OptionGroup group : this.groupList) {
            for (ConfigOption<?, ?> option : group.options()) {
                if (option.isDefault()) continue;
                json.add(option.key, option.toJson());
            }
        }
        return json;
    }

    public void loadJson(JsonObject json) {
        if (json != null) {
            for (Map.Entry jsonEntry : json.entrySet()) {
                ConfigOption<?, ?> option = this.findOption((String)jsonEntry.getKey());
                if (option == null) continue;
                option.readJson((JsonElement)jsonEntry.getValue());
            }
        }
    }
}
