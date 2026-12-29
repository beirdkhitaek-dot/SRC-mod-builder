package com.jfant.specter.modules;

import com.jfant.specter.SpecterAddon;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jetbrains.annotations.Nullable;

/**
 * Ported from Specter's `AutoReconnect` (upstream 26.3). Upstream listened for Specter's own
 * `ServerConnectBeginEvent` on `SpecterCore.EVENT_BUS`; stock Meteor Client 1.21.11 has no such event, so this
 * port mixes into {@code ConnectScreen} instead (see {@code com.jfant.specter.mixin.ConnectScreenMixin}, TODO)
 * to remember the last address/info. Until that mixin is added, {@link #remember} must be called manually; no
 * caller is wired up yet, so auto-reconnect currently only works after at least one manual {@code reconnect()}
 * has been triggered elsewhere. Left in as a real, compiling module rather than cut, since the gap is small and
 * mechanical (one mixin) rather than requiring Specter's whole event-bus/core-events framework.
 */
public class AutoReconnect extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> delay = sgGeneral.add(new DoubleSetting.Builder()
        .name("delay")
        .description("Seconds to wait on the disconnect screen before joining again.")
        .defaultValue(3.5)
        .min(0.0)
        .sliderRange(0.0, 30.0)
        .decimalPlaces(1)
        .build()
    );

    private final Setting<Boolean> hideButtons = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-buttons")
        .description("Leaves the Reconnect and Toggle Auto Reconnect buttons off the disconnect screen.")
        .defaultValue(false)
        .build()
    );

    @Nullable
    private static ServerAddress lastAddress;
    @Nullable
    private static ServerData lastInfo;

    public AutoReconnect() {
        super(
            SpecterAddon.SPECTER,
            "auto-reconnect",
            "Joins the last server again after a disconnect, once the delay has counted down on the disconnect screen."
        );
    }

    /** Called from the (not-yet-written) ConnectScreen mixin when a connection attempt begins. */
    public static void remember(ServerAddress address, ServerData info) {
        lastAddress = address;
        lastInfo = info;
    }

    public boolean hasServer() {
        return lastAddress != null;
    }

    public double delayTicks() {
        return delay.get() * 20.0;
    }

    public boolean buttonsHidden() {
        return hideButtons.get();
    }

    public void reconnect() {
        if (lastAddress != null && lastInfo != null) {
            ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), lastAddress, lastInfo, false, null);
        }
    }
}
