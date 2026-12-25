package dev.activityv4.module.adapter;

import dev.activityv4.module.Category;
import dev.activityv4.module.Module;

public abstract class HiddenClientModule
extends Module {
    protected HiddenClientModule(String moduleName, String moduleDescription, Category category) {
        super(moduleName, moduleDescription, category);
    }

    @Override
    public boolean showInGui() {
        return false;
    }

    public void disconnected() {
    }
}
