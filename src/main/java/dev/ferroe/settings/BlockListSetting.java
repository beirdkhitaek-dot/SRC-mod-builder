package dev.ferroe.settings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ferroe.util.Colors;
import dev.ferroe.util.BlockPickerFilter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class BlockListSetting extends Setting<List<BlockListSetting.Target>> {
   public static final int DEFAULT_COLOR = Colors.FERROE_ACCENT;
   private final Set<Identifier> ids = new HashSet<>();

   public BlockListSetting(String name, String description) {
      super(name, description, new ArrayList<>());
   }

   public List<Target> targets() {
      return this.value;
   }

   public int size() {
      return this.value.size();
   }

   public long enabledCount() {
      return this.value.stream().filter((t) -> t.enabled.get()).count();
   }

   public boolean contains(Identifier id) {
      return this.ids.contains(id);
   }

   public Target find(Block block) {
      if (block == null) {
         return null;
      }
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      if (id != null && this.ids.contains(id)) {
         for (Target t : this.value) {
            if (t.id().equals(id)) {
               return t;
            }
         }
      }
      return null;
   }

   public boolean isActive(Block block) {
      Target t = this.find(block);
      return t != null && t.enabled.get();
   }

   public Target add(Block block, boolean enabled, int color) {
      if (block == null || block == Blocks.AIR) {
         return null;
      }
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      if (id == null || this.ids.contains(id)) {
         return null;
      }
      Target target = new Target(id, block, enabled, color);
      this.value.add(target);
      this.ids.add(id);
      return target;
   }

   public void remove(Target target) {
      if (this.value.remove(target)) {
         this.ids.remove(target.id());
      }
   }

   public void clear() {
      this.value.clear();
      this.ids.clear();
   }

   public List<Block> searchRegistry(String rawQuery, int limit) {
      String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
      List<Block> out = new ArrayList<>();
      if (q.isEmpty() || limit <= 0) {
         return out;
      }
      for (Block block : BlockPickerFilter.pickableBlocks()) {
         if (this.ids.contains(BuiltInRegistries.BLOCK.getKey(block))) {
            continue;
         }
         Identifier id = BuiltInRegistries.BLOCK.getKey(block);
         if (id == null) {
            continue;
         }
         String path = id.getPath().toLowerCase(Locale.ROOT);
         String ns = id.getNamespace().toLowerCase(Locale.ROOT);
         String name = displayName(block).toLowerCase(Locale.ROOT);
         if (path.contains(q) || ns.contains(q) || name.contains(q)) {
            out.add(block);
            if (out.size() >= limit) {
               break;
            }
         }
      }
      return out;
   }

   public static String displayName(Block block) {
      try {
         return block.getName().getString();
      } catch (Throwable ignored) {
         Identifier id = BuiltInRegistries.BLOCK.getKey(block);
         return id != null ? id.getPath() : "block";
      }
   }

   public void seedDefaults() {
      this.clear();
   }

   public JsonElement toJson() {
      JsonArray arr = new JsonArray();
      for (Target t : this.value) {
         JsonObject o = new JsonObject();
         o.addProperty("id", t.id().toString());
         o.addProperty("enabled", t.enabled.get());
         o.addProperty("color", t.color.get());
         arr.add(o);
      }
      return arr;
   }

   public void fromJson(JsonElement element) {
      if (element == null || !element.isJsonArray()) {
         return;
      }
      this.clear();
      for (JsonElement el : element.getAsJsonArray()) {
         if (!el.isJsonObject()) {
            continue;
         }
         JsonObject o = el.getAsJsonObject();
         if (!o.has("id")) {
            continue;
         }
         Identifier id;
         try {
            id = Identifier.parse(o.get("id").getAsString());
         } catch (Exception ignored) {
            continue;
         }
         Block block = BuiltInRegistries.BLOCK.getValue(id);
         if (block != null && block != Blocks.AIR) {
            boolean en = !o.has("enabled") || o.get("enabled").getAsBoolean();
            int color = o.has("color") ? o.get("color").getAsInt() : DEFAULT_COLOR;
            this.add(block, en, color);
         }
      }
   }

   public static final class Target {
      private final Identifier id;
      private final Block block;
      public final BooleanSetting enabled;
      public final ColorSetting color;

      Target(Identifier id, Block block, boolean enabled, int color) {
         this.id = id;
         this.block = block;
         this.enabled = new BooleanSetting("Enabled", "Highlight this block", enabled);
         this.color = new ColorSetting(BlockListSetting.displayName(block), "Highlight color", color);
      }

      public Identifier id() {
         return this.id;
      }

      public Block block() {
         return this.block;
      }

      public String label() {
         return this.color.getName();
      }
   }
}
