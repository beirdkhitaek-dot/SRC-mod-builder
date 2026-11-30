package com.pvpranked.packet;

import net.minecraft.network.protocol.game.ClientGamePacketListener;

public abstract class WindChargeExplosionReader {
   public static WindChargeExplosionReader reader;

   public abstract void onExplosion(WindChargeExplosionS2CPacket var1, ClientGamePacketListener var2);
}
