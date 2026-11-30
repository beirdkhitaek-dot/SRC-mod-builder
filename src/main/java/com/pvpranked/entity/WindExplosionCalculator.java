package com.pvpranked.entity;

import net.minecraft.world.level.ExplosionDamageCalculator;

public class WindExplosionCalculator extends ExplosionDamageCalculator {
    public final float knockbackMultiplier;

    public WindExplosionCalculator(float knockbackMultiplier) {
        this.knockbackMultiplier = knockbackMultiplier;
    }
}
