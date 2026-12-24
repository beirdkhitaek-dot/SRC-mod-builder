package com.example.activityfinder;

import com.example.activityfinder.modules.BaseFinderModule;
import com.example.activityfinder.modules.ChunkFinderModule;
import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;

public class ActivityFinder extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();
    public static final Category CATEGORY = new Category("Activity Finder");

    @Override
    public void onInitialize() {
        LOG.info("Initializing Activity Finder");

        Modules.get().add(new BaseFinderModule());
        Modules.get().add(new ChunkFinderModule());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "com.example.activityfinder";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("example", "activity-finder");
    }
}
