package dev.gooba.addon;

import dev.gooba.addon.modules.GoobaChunkFinder;
import dev.gooba.addon.modules.GoobaSusChunkFinder;
import dev.gooba.addon.modules.GoobaSusChunkV2;
import dev.gooba.addon.modules.Tunneler;
import dev.gooba.addon.modules.GoobaFreeLook;
import dev.gooba.addon.modules.GoobaFreecam;
import dev.gooba.addon.modules.GoobaStutterDebug;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GoobaDAddon extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("Gooba D");
    public static final Category CATEGORY = new Category("Gooba D");

    @Override
    public void onInitialize() {
        LOG.info("Gooba D loaded");

        Modules.get().add(new GoobaSusChunkFinder());
        Modules.get().add(new GoobaSusChunkV2());
        Modules.get().add(new GoobaChunkFinder());
        Modules.get().add(new Tunneler());
        Modules.get().add(new GoobaFreeLook());
        Modules.get().add(new GoobaFreecam());
        Modules.get().add(new GoobaStutterDebug());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "dev.gooba.addon";
    }
}
