package com.example.timerewind;

import net.minecraftforge.fml.common.Mod;

@Mod(TimeRewindMod.MODID)
public class TimeRewindMod {
    public static final String MODID = "timerewind";

    public TimeRewindMod() {
        ModNetwork.register();
    }
}
