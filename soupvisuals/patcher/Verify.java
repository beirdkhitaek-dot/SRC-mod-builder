/**
 * Loads DiscordRPC from the given jar the way Minecraft would on a device where the Discord
 * native library cannot be loaded (this Linux box has no discord-rpc.so either).
 * Exit code 0 = DiscordRPC.INSTANCE is usable, 1 = class initialisation failed.
 *
 * usage: java -cp <jar>:<jna.jar>:build/tool Verify
 */
public class Verify {
    public static void main(String[] args) throws Exception {
        try {
            Class<?> c = Class.forName("padej.soup.api.system.discord.utils.DiscordRPC", true, Verify.class.getClassLoader());
            Object inst = c.getField("INSTANCE").get(null);
            if (inst == null) throw new IllegalStateException("INSTANCE is null");
            // call every method the mod uses; all of them must be harmless no-ops
            String[] noArg = {"Discord_Shutdown", "Discord_UpdateConnection", "Discord_RunCallbacks", "Discord_ClearPresence"};
            for (String n : noArg) c.getMethod(n).invoke(inst);
            c.getMethod("Discord_Initialize", String.class,
                    Class.forName("padej.soup.api.system.discord.utils.DiscordEventHandlers"), boolean.class, String.class)
                    .invoke(inst, "1363751101794619463", null, true, "");
            System.out.println("OK: " + inst + " hash=" + inst.hashCode() + " equals=" + inst.equals(inst));
        } catch (Throwable t) {
            Throwable r = t;
            while (r.getCause() != null) r = r.getCause();
            System.out.println("FAILED: " + t.getClass().getSimpleName() + " -> " + r);
            System.exit(1);
        }
    }
}
