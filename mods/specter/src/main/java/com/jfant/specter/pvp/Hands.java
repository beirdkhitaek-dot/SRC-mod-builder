package com.jfant.specter.pvp;

import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Hotbar lookups and the click helpers the macros use. Ported from Specter's {@code pvp.Hands}, rewritten for the 1.21.11
 * interaction API: upstream's 26.x {@code InteractionResult.Success} / {@code SwingSource} records do not exist there, so a
 * click that consumes the action swings the hand directly. Damage is read from the stack's attack-damage attribute instead
 * of Specter's {@code DamageUtils}.
 */
public final class Hands {
    public static final int READY = -2;
    public static final int NONE = -1;

    private Hands() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public static boolean canAct() {
        Minecraft mc = mc();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            return false;
        }
        return player.isAlive() && !player.isSpectator() && mc.gameMode.getPlayerMode() != GameType.SPECTATOR && !player.isUsingItem();
    }

    public static int hotbarSlot(Item item) {
        return hotbarSlot(stack -> stack.is(item));
    }

    public static int hotbarSlot(Predicate<ItemStack> wanted) {
        if (mc().player == null) {
            return -1;
        }
        Inventory inventory = mc().player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (wanted.test(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    /** Hotbar slot with the highest score (ignoring scores below 0), or -1. */
    public static int bestHotbar(ToDoubleFunction<ItemStack> score) {
        if (mc().player == null) {
            return -1;
        }
        Inventory inventory = mc().player.getInventory();
        int best = -1;
        double bestScore = -1.0;
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            double value = score.applyAsDouble(inventory.getItem(slot));
            if (value > bestScore) {
                bestScore = value;
                best = slot;
            }
        }
        return best;
    }

    public static int count(Item item) {
        if (mc().player == null) {
            return 0;
        }
        Inventory inventory = mc().player.getInventory();
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Where an item should come from: READY (already in a hand), a hotbar slot, or NONE. */
    public static int route(Item item) {
        LocalPlayer player = mc().player;
        if (player == null) {
            return -1;
        }
        if (player.getMainHandItem().is(item)) {
            return READY;
        }
        if (player.getOffhandItem().is(item) && passesClick(player.getMainHandItem())) {
            return READY;
        }
        return hotbarSlot(item);
    }

    /** True for stacks that a hit can be made with straight away (empty hand, weapons, totem). */
    public static boolean passesClick(ItemStack stack) {
        return stack.isEmpty() || stack.is(ItemTags.SWORDS) || stack.is(Items.MACE) || stack.is(Items.TOTEM_OF_UNDYING);
    }

    public static boolean startsFrom(ItemStack main, Item... own) {
        for (Item item : own) {
            if (main.is(item)) {
                return true;
            }
        }
        return passesClick(main) || Melee.isWeapon(main);
    }

    public static InteractionHand handOf(Item item) {
        LocalPlayer player = mc().player;
        return player != null && !player.getMainHandItem().is(item) && player.getOffhandItem().is(item)
            ? InteractionHand.OFF_HAND
            : InteractionHand.MAIN_HAND;
    }

    private static HitResult crosshairFor;
    private static HitResult crosshairResult;
    private static int crosshairTick = -1;

    /** What the crosshair is on, looking through anything that is not a crystal. Re-picked at most once per tick. */
    public static HitResult crosshair() {
        Minecraft mc = mc();
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult entityHit && !(entityHit.getEntity() instanceof EndCrystal) && mc.player != null) {
            int tick = mc.player.tickCount;
            if (hit != crosshairFor || tick != crosshairTick) {
                crosshairFor = hit;
                crosshairTick = tick;
                crosshairResult = mc.player.pick(mc.player.blockInteractionRange(), 1.0F, false);
            }
            return crosshairResult;
        }
        return hit;
    }

    public static boolean useOn(InteractionHand hand, BlockHitResult hit) {
        Minecraft mc = mc();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || ActionClaim.actedThisTick()) {
            return false;
        }
        InteractionResult result = mc.gameMode.useItemOn(player, hand, hit);
        if (result.consumesAction()) {
            player.swing(hand);
        }
        ActionClaim.claimTick(ActionClaim.Priority.MACRO);
        return true;
    }

    public static boolean use(InteractionHand hand) {
        Minecraft mc = mc();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || ActionClaim.actedThisTick()) {
            return false;
        }
        InteractionResult result = mc.gameMode.useItem(player, hand);
        if (result.consumesAction()) {
            player.swing(hand);
        }
        ActionClaim.claimTick(ActionClaim.Priority.MACRO);
        return true;
    }

    public static boolean attack(Entity target) {
        Minecraft mc = mc();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || target == null || target.isRemoved() || ActionClaim.actedThisTick()) {
            return false;
        }
        mc.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        ActionClaim.claimTick(ActionClaim.Priority.MACRO);
        return true;
    }

    /** Hotbar slot that hits {@code target} hardest: -2 if the held item already does damage, else the best slot, else -1. */
    public static int damagingRoute(Entity target) {
        LocalPlayer player = mc().player;
        if (player == null) {
            return -1;
        }
        if (attackDamage(player.getMainHandItem()) > 0.0F) {
            return READY;
        }
        int best = -1;
        float bestDamage = 0.0F;
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            float damage = attackDamage(player.getInventory().getItem(slot));
            if (damage > bestDamage) {
                best = slot;
                bestDamage = damage;
            }
        }
        return best;
    }

    /**
     * Damage a stack adds on top of the bare fist (its main-hand attack-damage modifiers; 0 for anything that is not a
     * weapon). Enchantments such as Sharpness are left out: they only change the ranking between weapons of equal base
     * damage. Replaces Specter's {@code DamageUtils} for the slot choice.
     */
    public static float attackDamage(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0F;
        }
        double[] total = {0.0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() == Attributes.ATTACK_DAMAGE.value() && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                total[0] += modifier.amount();
            }
        });
        return (float) total[0];
    }

    public static boolean coolingDown(ItemStack stack) {
        return mc().player != null && mc().player.getCooldowns().isOnCooldown(stack);
    }

    public static int pingMs() {
        Minecraft mc = mc();
        if (mc.getConnection() != null && mc.player != null) {
            PlayerInfo entry = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            return entry == null ? 0 : Math.max(0, entry.getLatency());
        }
        return 0;
    }

    public static int confirmTicks() {
        return Math.max(4, Math.min(20, pingMs() / 50 + 1 + 2));
    }
}
