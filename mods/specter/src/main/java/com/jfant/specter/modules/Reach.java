package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;

/**
 * Ported from Specter's `com.jfant.specter.modules.Reach` (upstream 26.3). The original used Specter's own
 * `com.jfant.specter.core.settings.*` setting classes (a renamed copy of Meteor's); here it is a plain Meteor
 * module using Meteor's own `meteordevelopment.meteorclient.settings.*` classes directly, since this port does
 * not re-implement Specter's settings framework (see README.md).
 *
 * Applies via {@link com.jfant.specter.mixin.PlayerReachMixin}, which adds {@link #entityExtra()} /
 * {@link #blockExtra()} onto {@code Player.blockInteractionRange()} / {@code Player.entityInteractionRange()}
 * (the 1.21.11-era reach-distance methods official mappings expose on the client player), replacing the 26.3
 * renderpearl-era reach hooks the upstream module no longer needed to touch directly.
 */
public class Reach extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> entityExtra = sgGeneral.add(new DoubleSetting.Builder()
        .name("entity-reach")
        .description("Blocks added to your 3-block hit range. Any amount over 0 can be flagged by a reach check; the less, the rarer.")
        .defaultValue(0.2)
        .range(0.0, 2.0)
        .sliderRange(0.0, 2.0)
        .decimalPlaces(2)
        .build()
    );

    private final Setting<Double> blockExtra = sgGeneral.add(new DoubleSetting.Builder()
        .name("block-reach")
        .description("Blocks added to your 4.5-block reach for breaking and placing.")
        .defaultValue(0.0)
        .range(0.0, 2.0)
        .sliderRange(0.0, 2.0)
        .decimalPlaces(2)
        .build()
    );

    private static Reach instance;

    public Reach() {
        super(
            SpecterAddon.SPECTER,
            "reach",
            "Hit players and mobs (and reach blocks) from further away, up to 2 extra blocks. Any extra can be flagged by a reach check - keep it small."
        );
        instance = this;
    }

    public static double entityExtra() {
        return instance != null && instance.isActive() ? instance.entityExtra.get() : 0.0;
    }

    public static double blockExtra() {
        return instance != null && instance.isActive() ? instance.blockExtra.get() : 0.0;
    }
}
