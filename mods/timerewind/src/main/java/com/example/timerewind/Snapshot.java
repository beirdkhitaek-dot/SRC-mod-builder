package com.example.timerewind;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A frozen copy of one player's state at one moment. */
public class Snapshot {
    private final ResourceKey<Level> dimension;
    private final double x, y, z;
    private final float yRot, xRot;
    private final float health;
    private final int food;
    private final float saturation;
    private final int xpLevel;
    private final float xpProgress;
    private final int xpTotal;
    private final ListTag inventory;
    private final List<MobEffectInstance> effects;

    private Snapshot(ResourceKey<Level> dimension, double x, double y, double z, float yRot, float xRot,
                     float health, int food, float saturation, int xpLevel, float xpProgress, int xpTotal,
                     ListTag inventory, List<MobEffectInstance> effects) {
        this.dimension = dimension;
        this.x = x; this.y = y; this.z = z;
        this.yRot = yRot; this.xRot = xRot;
        this.health = health;
        this.food = food;
        this.saturation = saturation;
        this.xpLevel = xpLevel;
        this.xpProgress = xpProgress;
        this.xpTotal = xpTotal;
        this.inventory = inventory;
        this.effects = effects;
    }

    public static Snapshot capture(ServerPlayer p) {
        List<MobEffectInstance> fx = new ArrayList<>();
        for (MobEffectInstance e : p.getActiveEffects()) {
            fx.add(new MobEffectInstance(e));
        }
        return new Snapshot(
                p.serverLevel().dimension(),
                p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(),
                p.getHealth(),
                p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel(),
                p.experienceLevel, p.experienceProgress, p.totalExperience,
                p.getInventory().save(new ListTag()), fx);
    }

    /** Position, rotation, health and hunger only. Cheap enough to run every couple of ticks while rewinding. */
    public void applyLight(ServerPlayer p) {
        ServerLevel level = p.server.getLevel(dimension);
        if (level == null) return;
        p.teleportTo(level, x, y, z, yRot, xRot);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.clearFire();
        p.setHealth(health);
        p.getFoodData().setFoodLevel(food);
        p.getFoodData().setSaturation(saturation);
    }

    /** Everything: light state plus inventory, effects and experience. */
    public void apply(ServerPlayer p) {
        applyLight(p);

        p.getInventory().clearContent();
        p.getInventory().load(inventory);
        p.inventoryMenu.broadcastChanges();
        if (p.containerMenu != p.inventoryMenu) p.containerMenu.broadcastChanges();

        p.removeAllEffects();
        for (MobEffectInstance e : effects) {
            p.addEffect(new MobEffectInstance(e));
        }

        p.experienceLevel = xpLevel;
        p.experienceProgress = xpProgress;
        p.totalExperience = xpTotal;
        p.connection.send(new ClientboundSetExperiencePacket(xpProgress, xpTotal, xpLevel));
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("dim", dimension.location().toString());
        t.putDouble("x", x); t.putDouble("y", y); t.putDouble("z", z);
        t.putFloat("yRot", yRot); t.putFloat("xRot", xRot);
        t.putFloat("health", health);
        t.putInt("food", food);
        t.putFloat("sat", saturation);
        t.putInt("xpLevel", xpLevel);
        t.putFloat("xpProgress", xpProgress);
        t.putInt("xpTotal", xpTotal);
        t.put("inv", inventory);
        ListTag fx = new ListTag();
        for (MobEffectInstance e : effects) {
            fx.add(e.save(new CompoundTag()));
        }
        t.put("effects", fx);
        return t;
    }

    public static Snapshot load(CompoundTag t) {
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("dim")));
        List<MobEffectInstance> fx = new ArrayList<>();
        ListTag fxTag = t.getList("effects", Tag.TAG_COMPOUND);
        for (int i = 0; i < fxTag.size(); i++) {
            MobEffectInstance e = MobEffectInstance.load(fxTag.getCompound(i));
            if (e != null) fx.add(e);
        }
        return new Snapshot(dim,
                t.getDouble("x"), t.getDouble("y"), t.getDouble("z"),
                t.getFloat("yRot"), t.getFloat("xRot"),
                t.getFloat("health"), t.getInt("food"), t.getFloat("sat"),
                t.getInt("xpLevel"), t.getFloat("xpProgress"), t.getInt("xpTotal"),
                t.getList("inv", Tag.TAG_COMPOUND), fx);
    }
}
