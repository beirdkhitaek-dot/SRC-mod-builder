package dev.activityv4.feature.option;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

public abstract class ListOption<E, S extends ListOption<E, S>>
extends ConfigOption<List<E>, S> {
    private Predicate<E> entryFilter = anyEntry -> true;

    protected ListOption(String optionKey, String optionDescription, Collection<E> defaultEntries) {
        super(optionKey, optionDescription, List.copyOf(defaultEntries));
    }

    public S filterEntries(Predicate<E> filter) {
        this.entryFilter = filter;
        return (S)this;
    }

    public boolean isAllowed(E entry) {
        return entry != null && this.entryFilter.test(entry);
    }

    public boolean containsEntry(E entry) {
        return ((List)this.currentValue).contains(entry);
    }

    public void addEntry(E entry) {
        if (this.isAllowed(entry) && !((List)this.currentValue).contains(entry)) {
            ArrayList<E> updated = new ArrayList<E>((Collection)this.currentValue);
            updated.add(entry);
            this.set(updated);
        }
    }

    public void removeEntry(E entry) {
        if (((List)this.currentValue).contains(entry)) {
            ArrayList remaining = new ArrayList((Collection)this.currentValue);
            remaining.remove(entry);
            this.set(remaining);
        }
    }

    @Override
    protected List<E> sanitize(List<E> entries) {
        if (entries == null) {
            return null;
        }
        ArrayList<E> cleaned = new ArrayList<E>(entries.size());
        for (E candidateEntry : entries) {
            if (candidateEntry == null || cleaned.contains(candidateEntry) || this.entryFilter != null && !this.entryFilter.test(candidateEntry)) continue;
            cleaned.add(candidateEntry);
        }
        return List.copyOf(cleaned);
    }

    protected abstract String encodeEntry(E entry);

    protected abstract E decodeEntry(String encodedEntry);

    @Override
    public JsonElement toJson() {
        JsonArray array = new JsonArray();
        for (E storedEntry : this.currentValue) {
            array.add(this.encodeEntry(storedEntry));
        }
        return array;
    }

    @Override
    public void readJson(JsonElement element) {
        if (element != null && element.isJsonArray()) {
            ArrayList<E> decodedEntries = new ArrayList<E>();
            for (JsonElement item : element.getAsJsonArray()) {
                E decoded;
                if (!item.isJsonPrimitive() || (decoded = this.decodeEntry(item.getAsString())) == null) continue;
                decodedEntries.add(decoded);
            }
            this.setSilently(decodedEntries);
        }
    }

    @Override
    public String displayValue() {
        String countText;
        if (((List)this.currentValue).size() == 1) {
            countText = "1 entry";
        } else {
            int entryCount = ((List)this.currentValue).size();
            countText = entryCount + " entries";
        }
        return countText;
    }
}
