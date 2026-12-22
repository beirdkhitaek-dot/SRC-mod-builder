package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;

/**
 * Keeps other players' hitboxes at standing size no matter what they are doing.
 * <p>
 * Sneaking, crawling and swimming all shrink a player's box, which is why a
 * crouching target is harder to land hits on. Reporting their pose as standing
 * keeps the box at full height client-side, so aim stays consistent.
 * <p>
 * This is a blunter hook than {@link HitBoxModule} — pose feeds the whole
 * client-side box, so a sneaking player will also <em>render</em> upright. That
 * visible difference is the trade-off, and it is why the module ships as its
 * own toggle rather than folded into HitBox.
 * <p>
 * No settings: matches the reference implementation, which has none.
 */
public class StaticHitBoxesModule extends Module {
    public StaticHitBoxesModule() {
        super("Static HitBoxes",
                "Keeps other players' hitboxes standing-size while they sneak, crawl or swim",
                Category.COMBAT);
    }
}
