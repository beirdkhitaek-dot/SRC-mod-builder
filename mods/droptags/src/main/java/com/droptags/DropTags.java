package com.droptags;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * dropTags: shows "<item name> xN" above dropped items.
 *
 * Each client tick, nearby ItemEntity objects get a LOCAL custom name (client-side only,
 * never sent to the server). The vanilla renderer already draws custom-name tags, so there
 * is no custom rendering code. Only dropped items are touched, and it only uses data the
 * game already gives the client, so it gives no unfair advantage.
 */
public class DropTags implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("droptags");

    /** Items we tagged, by entity id, so we can remove tags we added. */
    private final Map<Integer, ItemEntity> tagged = new HashMap<>();

    /** Opens the config screen directly, with no Mod Menu/key-library dependency. Default: unbound. */
    private static KeyMapping openConfigKey;

    /** 1.21.11 replaced the raw string category with a registered Category object. */
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("droptags", "general"));

    @Override
    public void onInitializeClient() {
        DropTagsConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);

        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.droptags.open_config",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(), // unbound by default; set in Controls > dropTags
                CATEGORY
        ));
    }

    private void onTick(Minecraft client) {
        while (openConfigKey != null && openConfigKey.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new DropTagsConfigScreen(null));
            }
        }

        if (client.level == null || client.player == null) {
            tagged.clear();
            return;
        }

        String[] filters = parseFilter(DropTagsConfig.filter);

        for (Entity e : client.level.entitiesForRendering()) {
            if (!(e instanceof ItemEntity item) || item.isRemoved()) continue;

            ItemStack stack = item.getItem();
            boolean show = DropTagsConfig.enabled
                    && item.distanceTo(client.player) <= DropTagsConfig.maxDistance
                    && stack.getCount() >= DropTagsConfig.minCount
                    && matchesFilter(stack, filters);

            if (show) {
                Component label = buildLabel(stack);
                Component current = item.getCustomName();
                if (current == null || !current.getString().equals(label.getString())) {
                    item.setCustomName(label);
                }
                item.setCustomNameVisible(true);
                tagged.put(item.getId(), item);
            } else if (tagged.remove(item.getId()) != null) {
                clear(item);
            }
        }

        // Drop bookkeeping for items that vanished or were picked up.
        tagged.values().removeIf(Entity::isRemoved);
    }

    private static Component buildLabel(ItemStack stack) {
        Component name = DropTagsConfig.colorByRarity
                ? stack.getStyledHoverName()                       // rarity-colored, like the item tooltip
                : Component.literal(stack.getHoverName().getString());
        if (DropTagsConfig.showCount && stack.getCount() > 1) {
            return name.copy().append(Component.literal(" x" + stack.getCount()).withStyle(ChatFormatting.GRAY));
        }
        return name;
    }

    private static String[] parseFilter(String raw) {
        if (raw == null || raw.isBlank()) return new String[0];
        String[] parts = raw.toLowerCase(Locale.ROOT).split(",");
        for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim();
        return parts;
    }

    private static boolean matchesFilter(ItemStack stack, String[] filters) {
        if (filters.length == 0) return true;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        for (String f : filters) {
            if (!f.isEmpty() && name.contains(f)) return true;
        }
        return false;
    }

    private static void clear(ItemEntity item) {
        item.setCustomName(null);
        item.setCustomNameVisible(false);
    }

    /** Called when the config screen changes settings, so stale tags are cleaned up next tick. */
    public static void onConfigChanged() {
        DropTagsConfig.save();
    }
}
