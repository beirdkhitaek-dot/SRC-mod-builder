package dev.ferroe.render.nanovg;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryUtil;

/**
 * Loads category / UI icons as SVG rasters (Lucide-style 24×24 strokes).
 * Rasterized at native resolution with linear filtering for clean 16–18px GUI display.
 */
public final class NVGIcons {
   private static final int RASTER_SIZE = 192;
   private static final Map<String, Integer> ICONS = new HashMap<>();
   private static boolean loaded;

   private NVGIcons() {
   }

   public static int get(String iconId) {
      ensureLoaded();
      return ICONS.getOrDefault(iconId, -1);
   }

   public static int get(Category category) {
      ensureLoaded();
      return ICONS.getOrDefault(category.getIconId(), -1);
   }

   private static void ensureLoaded() {
      if (loaded) {
         return;
      }
      loaded = true;
      for (Category category : Category.values()) {
         int handle = loadSvg("assets/ferroclient/icons/" + category.getIconId() + ".svg");
         if (handle > 0) {
            ICONS.put(category.getIconId(), handle);
         }
      }
      for (String extra : new String[]{"themes", "search", "configs", "player", "movement"}) {
         int handle = loadSvg("assets/ferroclient/icons/" + extra + ".svg");
         if (handle > 0) {
            ICONS.put(extra, handle);
         }
      }
   }

   private static int loadSvg(String resourcePath) {
      long ctx = NVGRenderer.get().ctx();
      if (ctx == 0L) {
         return -1;
      }
      try (InputStream in = NVGIcons.class.getClassLoader().getResourceAsStream(resourcePath)) {
         if (in == null) {
            FerroeClient.LOGGER.warn("Icon resource missing: {}", resourcePath);
            return -1;
         }
         String svg = new String(in.readAllBytes(), StandardCharsets.UTF_8);
         // Force white ink so NanoVG tinting can apply the theme accent cleanly.
         svg = svg.replaceAll("#[0-9a-fA-F]{6}", "#ffffff")
            .replaceAll("#[0-9a-fA-F]{3}\\b", "#fff")
            .replace("currentColor", "#ffffff")
            .replace("\"black\"", "\"white\"")
            .replace("\"#000\"", "\"#fff\"")
            .replace("\"#000000\"", "\"#ffffff\"");

         ByteBuffer svgData = MemoryUtil.memUTF8(svg, true);
         ByteBuffer units = MemoryUtil.memASCII("px");
         NSVGImage image = null;
         long rasterizer = 0L;
         ByteBuffer pixels = null;
         try {
            image = NanoSVG.nsvgParse(svgData, units, 96.0F);
            if (image == null) {
               return -1;
            }
            rasterizer = NanoSVG.nsvgCreateRasterizer();
            float scale = (float) RASTER_SIZE / Math.max(image.width(), image.height());
            int bytes = RASTER_SIZE * RASTER_SIZE * 4;
            pixels = MemoryUtil.memAlloc(bytes);
            // Clear to transparent so soft AA edges don't pick up garbage.
            for (int i = 0; i < bytes; i++) {
               pixels.put(i, (byte) 0);
            }
            NanoSVG.nsvgRasterize(rasterizer, image, 0.0F, 0.0F, scale, pixels, RASTER_SIZE, RASTER_SIZE, RASTER_SIZE * 4);
            return NanoVG.nvgCreateImageRGBA(ctx, RASTER_SIZE, RASTER_SIZE, 0, pixels);
         } finally {
            if (pixels != null) {
               MemoryUtil.memFree(pixels);
            }
            if (rasterizer != 0L) {
               NanoSVG.nsvgDeleteRasterizer(rasterizer);
            }
            if (image != null) {
               NanoSVG.nsvgDelete(image);
            }
            MemoryUtil.memFree(svgData);
            MemoryUtil.memFree(units);
         }
      } catch (Exception e) {
         FerroeClient.LOGGER.error("Failed to rasterize icon {}", resourcePath, e);
         return -1;
      }
   }
}
