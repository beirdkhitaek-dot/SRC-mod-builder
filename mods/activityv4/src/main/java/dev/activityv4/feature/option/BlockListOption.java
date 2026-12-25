package dev.activityv4.feature.option;

import java.util.Collection;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class BlockListOption
extends ListOption<Block, BlockListOption> {
    public BlockListOption(String optionKey, String optionDescription, Collection<Block> defaultBlocks) {
        super(optionKey, optionDescription, defaultBlocks);
    }

    @Override
    protected String encodeEntry(Block block) {
        return Registries.BLOCK.getId(block).toString();
    }

    @Override
    protected Block decodeEntry(String blockId) {
        Identifier identifier = Identifier.tryParse(blockId);
        return identifier != null && Registries.BLOCK.containsId(identifier) ? Registries.BLOCK.get(identifier) : null;
    }
}
