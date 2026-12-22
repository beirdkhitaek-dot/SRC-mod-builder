package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;

/**
 * Removes an end crystal from the client world the instant you attack it.
 * <p>
 * The server does not confirm the kill until it processes the hit, and until
 * that round trip completes the client still sees the crystal sitting there.
 * Its hitbox keeps failing the "nothing is in the way" test, so the next
 * placement is blocked for a full ping cycle. Discarding it locally closes that
 * gap — the attack packet has already gone out, so the server sees nothing
 * different, only the local view catches up sooner.
 * <p>
 * No settings: it either does this or it does not.
 */
public class CrystalOptimizerModule extends Module {
    public CrystalOptimizerModule() {
        super("Crystal Optimizer",
                "Clears crystals client-side the moment you hit them so the next place lands sooner",
                Category.COMBAT);
    }
}
