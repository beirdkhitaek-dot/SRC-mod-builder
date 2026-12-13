package padej.soup.android;

import java.lang.reflect.Proxy;
import padej.soup.api.system.discord.utils.DiscordRPC;

/**
 * Stand-in for the Discord RPC native library.
 *
 * SoupVisuals only ships a Windows discord-rpc.dll. On Android launchers
 * (PojavLauncher, ZalithLauncher, ...) JNA cannot load it, which used to crash
 * the mod while Minecraft was starting. When the real library cannot be loaded,
 * DiscordRPC.INSTANCE is set to this do-nothing object instead, so the rest of
 * the mod works and only Discord Rich Presence is switched off.
 */
public final class NoopDiscord {
    private NoopDiscord() {}

    public static DiscordRPC create() {
        System.out.println("[SoupVisuals] Discord RPC is not available on this device, Rich Presence is turned off.");
        return (DiscordRPC) Proxy.newProxyInstance(
                DiscordRPC.class.getClassLoader(),
                new Class<?>[] {DiscordRPC.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        case "toString": return "NoopDiscordRPC";
                        default: return null; // every Discord_* method returns void
                    }
                });
    }
}
