package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.donut.FakeStatsModule;
import dev.ferroe.module.modules.misc.NameProtectModule;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiSidebarMixin {
    @Unique
    private boolean ferroeclient$sidebarTitleWidth;

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"))
    private void ferroeclient$beginSidebar(GuiGraphics guiGraphics, Objective objective, CallbackInfo ci) {
        this.ferroeclient$sidebarTitleWidth = true;
        FakeStatsModule fs = fakeStats();
        if (fs != null) {
            fs.beginSidebar();
        }
    }

    /**
     * Width of the text actually drawn, so the box always fits its contents.
     * <p>
     * This used to return {@code min(serverWidth, displayedWidth)}, which meant
     * the sidebar could only ever shrink. A fake name longer than the real one
     * then overflowed the box and got clipped. Measuring the rewritten line
     * directly lets it grow or shrink to match, and it does so from the text
     * itself rather than by guessing which row holds a name.
     */
    @Redirect(
        method = "displayScoreboardSidebar",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"
        )
    )
    private int ferroeclient$sidebarWidth(Font font, FormattedText text) {
        if (!(text instanceof Component component)) {
            return font.width(text);
        }
        Component display;
        if (this.ferroeclient$sidebarTitleWidth) {
            this.ferroeclient$sidebarTitleWidth = false;
            display = applyNameProtect(component);
        } else {
            FakeStatsModule fs = fakeStats();
            if (fs != null) {
                try {
                    display = applyNameProtect(fs.rewriteForWidth(component));
                } catch (Exception ignored) {
                    display = applyNameProtect(component);
                }
            } else {
                display = applyNameProtect(component);
            }
        }
        return font.width(display);
    }

    @ModifyArg(
        method = "displayScoreboardSidebar",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
            ordinal = 1
        ),
        index = 1
    )
    private Component ferroeclient$lineText(Component text) {
        return rewriteSidebar(text);
    }

    /** Also rewrite the objective title (top of DonutSMP sidebar). */
    @ModifyArg(
        method = "displayScoreboardSidebar",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
            ordinal = 0
        ),
        index = 1
    )
    private Component ferroeclient$titleText(Component text) {
        return applyNameProtect(text);
    }

    private static Component rewriteSidebar(Component text) {
        Component out = text;
        FakeStatsModule fs = fakeStats();
        if (fs != null) {
            try {
                out = fs.rewriteForDraw(out);
            } catch (Exception ignored) {
            }
        }
        return applyNameProtect(out);
    }

    private static Component applyNameProtect(Component text) {
        NameProtectModule np = nameProtect();
        return np != null ? np.censorChat(text) : text;
    }

    private static FakeStatsModule fakeStats() {
        ModuleManager m = FerroeClient.modules();
        return m != null && m.fakeStats != null && m.fakeStats.isEnabled() ? m.fakeStats : null;
    }

    private static NameProtectModule nameProtect() {
        ModuleManager m = FerroeClient.modules();
        return m != null && m.nameProtect != null && m.nameProtect.isEnabled() ? m.nameProtect : null;
    }
}
