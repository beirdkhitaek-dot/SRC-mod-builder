package dev.activityv4.feature.option;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

public final class OptionGroup {
    public final String title;
    private final List<ConfigOption<?, ?>> optionList = new ArrayList();
    public boolean expanded = true;

    OptionGroup(String groupTitle) {
        this.title = groupTitle;
    }

    public List<ConfigOption<?, ?>> options() {
        return Collections.unmodifiableList(this.optionList);
    }

    public <S extends ConfigOption<?, ?>> S addOption(S option) {
        this.optionList.add(option);
        return option;
    }

    public ToggleOption addToggle(String optionKey, String description, boolean initialState) {
        return this.addOption(new ToggleOption(optionKey, description, initialState));
    }

    public IntegerOption addInteger(String optionKey, String description, int initialValue, int minimum, int maximum) {
        return this.addOption(new IntegerOption(optionKey, description, initialValue, minimum, maximum));
    }

    public DecimalOption addDecimal(String optionKey, String description, double initialValue, double minimum, double maximum) {
        return this.addOption(new DecimalOption(optionKey, description, initialValue, minimum, maximum));
    }

    public <E extends Enum<E>> ChoiceOption<E> addChoice(String optionKey, String description, E initialChoice) {
        return this.addOption(new ChoiceOption<E>(optionKey, description, initialChoice));
    }

    public ColorOption addColor(String optionKey, String description, int initialColor) {
        return this.addOption(new ColorOption(optionKey, description, initialColor));
    }

    public TextOption addText(String optionKey, String description, String initialText) {
        return this.addOption(new TextOption(optionKey, description, initialText));
    }

    public StringListOption addStringList(String optionKey, String description, Collection<String> initialEntries) {
        return this.addOption(new StringListOption(optionKey, description, initialEntries));
    }

    public BlockListOption addBlockList(String optionKey, String description, Collection<Block> initialBlocks) {
        return this.addOption(new BlockListOption(optionKey, description, initialBlocks));
    }

    public ItemListOption addItemList(String optionKey, String description, Collection<Item> initialItems) {
        return this.addOption(new ItemListOption(optionKey, description, initialItems));
    }
}
