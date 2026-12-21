package dev.ferroe.render;

import dev.ferroe.render.nanovg.NVGRenderer;

public interface NvgDrawable {
    void renderNvg(NVGRenderer vg, float mouseX, float mouseY, float uiWidth, float uiHeight);
}
