package dev.activityv4.feature.option;

import java.util.Collection;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class ItemListOption
extends ListOption<Item, ItemListOption> {
    public ItemListOption(String optionKey, String optionDescription, Collection<Item> defaultItems) {
        super(optionKey, optionDescription, defaultItems);
    }

    @Override
    protected String encodeEntry(Item item) {
        return Registries.ITEM.getId(item).toString();
    }

    @Override
    protected Item decodeEntry(String itemId) {
        Identifier identifier = Identifier.tryParse(itemId);
        return identifier != null && Registries.ITEM.containsId(identifier) ? Registries.ITEM.get(identifier) : null;
    }
}
