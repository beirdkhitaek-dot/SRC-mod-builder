package com.pvpranked;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class ExplosionUtil {
    /** Wind explosions never break blocks, so only knockback and effects are needed. */
    public static void windExplosion(ServerLevel level, Entity source, ExplosionDamageCalculator calculator, Vec3 pos, float power) {
        Explosion explosion = new Explosion(level, source, null, calculator, pos.x, pos.y, pos.z, power, false, Explosion.BlockInteraction.KEEP);
        explosion.explode();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos) < 4096.0) {
                Network.send(player, pos, Optional.ofNullable(explosion.getHitPlayers().get(player)));
            }
        }
    }
}
