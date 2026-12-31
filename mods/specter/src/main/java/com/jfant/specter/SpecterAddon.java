package com.jfant.specter;

import com.jfant.specter.modules.AutoReconnect;
import com.jfant.specter.modules.BlockHighlight;
import com.jfant.specter.modules.CombatSettings;
import com.jfant.specter.modules.HoleEsp;
import com.jfant.specter.modules.JumpReset;
import com.jfant.specter.modules.MaceSwap;
import com.jfant.specter.modules.Reach;
import com.jfant.specter.modules.ShieldBreaker;
import com.jfant.specter.modules.Triggerbot;
import com.jfant.specter.modules.WTap;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for the 1.21.11 port of Specter Client, built as a Meteor Client addon.
 *
 * Specter upstream (26.3) reimplements Meteor's whole framework (module system, settings, GUI, HUD, commands,
 * ModMenu integration) inside its own `com.jfant.specter.core` package as a Meteor fork-with-deltas. Reversing
 * ~600 files of that framework by hand back to 1.21.11 APIs, with no compiler to check against until the very
 * end, was judged too high-risk for this pass. Instead this port depends directly on the stock Meteor Client
 * 1.21.11 build for the framework (Module, SettingGroup, Category, the mod menu screen, HUD, commands, etc. -
 * all of Specter's own `core` deltas on top of that framework were NOT re-applied here) and re-implements
 * Specter's own gameplay modules as ordinary Meteor modules in this one category. See README.md.
 */
public class SpecterAddon extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("Specter");
    public static final Category SPECTER = new Category("Specter");

    @Override
    public void onInitialize() {
        LOG.info("Initializing Specter (1.21.11 port, " + SpecterBuild.VERSION + ")");

        Modules.get().add(new Reach());
        Modules.get().add(new AutoReconnect());

        // Combat batch (1.1.0): the shared Combat settings first, then the modules that read them.
        Modules.get().add(new CombatSettings());
        Modules.get().add(new Triggerbot());
        Modules.get().add(new MaceSwap());
        Modules.get().add(new ShieldBreaker());
        Modules.get().add(new WTap());
        Modules.get().add(new JumpReset());

        // ESP
        Modules.get().add(new BlockHighlight());
        Modules.get().add(new HoleEsp());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(SPECTER);
    }

    @Override
    public String getPackage() {
        return "com.jfant.specter";
    }
}
