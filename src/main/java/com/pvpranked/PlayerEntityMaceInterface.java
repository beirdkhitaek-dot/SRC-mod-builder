package com.pvpranked;

import net.minecraft.world.phys.Vec3;

public interface PlayerEntityMaceInterface {
    void faithfulmace$clear();
    Vec3 faithfulmace$impactPos();
    void faithfulmace$setImpactPos(Vec3 pos);
    boolean faithfulmace$ignoreFall();
    void faithfulmace$setIgnoreFall(boolean value);
    boolean faithfulmace$extraParticles();
    void faithfulmace$setExtraParticles(boolean value);
}
