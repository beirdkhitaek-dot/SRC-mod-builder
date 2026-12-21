package dev.ferroe.util;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.MutableComponent;

public final class Amounts {
   private static final String[] SUFFIX = new String[]{"qt", "q", "t", "b", "m", "k"};
   private static final String[] DISPLAY = new String[]{"QT", "Q", "T", "B", "M", "k"};
   private static final int[] POWER = new int[]{18, 15, 12, 9, 6, 3};
   private static final Pattern NUMBER = Pattern.compile("\\d[\\d.,]*(?:\\s?(?:[qQ][tT]|[kKmMbBtTqQ]))?");

   private Amounts() {
   }

   public static double parse(String raw) {
      if (raw == null) {
         return Double.NaN;
      } else {
         String s;
         for(s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[,\\s_]", ""); !s.isEmpty() && (s.charAt(0) == '$' || s.charAt(0) == 8364 || s.charAt(0) == 163); s = s.substring(1)) {
         }

         if (s.isEmpty()) {
            return Double.NaN;
         } else {
            for(int i = 0; i < SUFFIX.length; ++i) {
               if (s.endsWith(SUFFIX[i]) && s.length() > SUFFIX[i].length()) {
                  String num = s.substring(0, s.length() - SUFFIX[i].length());

                  try {
                     return Double.parseDouble(num) * Math.pow((double)10.0F, (double)POWER[i]);
                  } catch (NumberFormatException var5) {
                     return Double.NaN;
                  }
               }
            }

            try {
               return Double.parseDouble(s);
            } catch (NumberFormatException var6) {
               return Double.NaN;
            }
         }
      }
   }

   public static String shortForm(double n) {
      double abs = Math.abs(n);

      for(int i = 0; i < POWER.length; ++i) {
         double pow = Math.pow((double)10.0F, (double)POWER[i]);
         if (abs >= pow) {
            double v = (double)Math.round(n / pow * (double)10.0F) / (double)10.0F;
            String var10000 = trimZero(v);
            return var10000 + DISPLAY[i];
         }
      }

      return Long.toString(Math.round(n));
   }

   public static String comma(double n) {
      return String.format(Locale.US, "%,d", (long)Math.floor(n));
   }

   public static String plain(double n) {
      return Long.toString((long)Math.floor(n));
   }

   public static String format(double n, String mode) {
      byte var4 = -1;
      switch (mode.hashCode()) {
         case 77195690:
            if (mode.equals("Plain")) {
               var4 = 1;
            }
            break;
         case 79860828:
            if (mode.equals("Short")) {
               var4 = 0;
            }
      }

      String var10000;
      switch (var4) {
         case 0 -> var10000 = shortForm(n);
         case 1 -> var10000 = plain(n);
         default -> var10000 = comma(n);
      }

      return var10000;
   }

   private static String trimZero(double v) {
      return v == Math.floor(v) && !Double.isInfinite(v) ? Long.toString((long)v) : String.valueOf(v);
   }

   public static int[] lastNumberSpan(String text) {
      Matcher m = NUMBER.matcher(text);
      int start = -1;

      int end;
      for(end = -1; m.find(); end = m.end()) {
         start = m.start();
      }

      return start < 0 ? null : new int[]{start, end};
   }

   public static int[] valueSpan(String text) {
      for(int i = 0; i < text.length(); ++i) {
         if (Character.isDigit(text.charAt(i))) {
            return new int[]{i, text.length()};
         }
      }

      return null;
   }

   public static net.minecraft.network.chat.Component replaceNumberStyled(net.minecraft.network.chat.Component original, String replacement) {
      net.minecraft.network.chat.Component spliced = spliceStyled(original, replacement, false);
      // DonutSMP icon fonts often use private-use glyphs instead of ASCII digits — fall back to last token.
      return spliced != original ? spliced : replaceTrailingToken(original, replacement);
   }

   public static net.minecraft.network.chat.Component replaceValueStyled(net.minecraft.network.chat.Component original, String replacement) {
      net.minecraft.network.chat.Component spliced = spliceStyled(original, replacement, true);
      return spliced != original ? spliced : replaceTrailingToken(original, replacement);
   }

   /**
    * When the value is a resource-pack glyph (no ASCII digits), replace the last whitespace-separated
    * token while keeping the icon/prefix and its style (e.g. green {@code $ } + amount).
    */
   public static net.minecraft.network.chat.Component replaceTrailingToken(net.minecraft.network.chat.Component original, String replacement) {
      if (original == null || replacement == null) {
         return original;
      }
      List<net.minecraft.network.chat.Style> styles = new ArrayList<>();
      List<String> parts = new ArrayList<>();
      original.visit((style, str) -> {
         styles.add(style);
         parts.add(str);
         return Optional.empty();
      }, net.minecraft.network.chat.Style.EMPTY);
      StringBuilder sb = new StringBuilder();
      for (String p : parts) {
         sb.append(p);
      }
      String flat = sb.toString();
      if (flat.isBlank()) {
         return original;
      }
      int end = flat.length();
      while (end > 0 && Character.isWhitespace(flat.charAt(end - 1))) {
         end--;
      }
      int start = end;
      while (start > 0 && !Character.isWhitespace(flat.charAt(start - 1))) {
         start--;
      }
      if (start >= end) {
         // Entire line is the value (or empty prefix) — rebuild with last style.
         net.minecraft.network.chat.Style st = styles.isEmpty() ? net.minecraft.network.chat.Style.EMPTY : styles.get(styles.size() - 1);
         return net.minecraft.network.chat.Component.literal(replacement).setStyle(replacementStyle(st));
      }
      return spliceRange(parts, styles, start, end, replacement);
   }

   private static net.minecraft.network.chat.Component spliceStyled(net.minecraft.network.chat.Component original, String replacement, boolean toEnd) {
      List<net.minecraft.network.chat.Style> styles = new ArrayList<>();
      List<String> parts = new ArrayList<>();
      original.visit((style, str) -> {
         styles.add(style);
         parts.add(str);
         return Optional.empty();
      }, net.minecraft.network.chat.Style.EMPTY);
      StringBuilder sb = new StringBuilder();

      for(String p : parts) {
         sb.append(p);
      }

      int[] span = toEnd ? valueSpan(sb.toString()) : lastNumberSpan(sb.toString());
      if (span == null) {
         return original;
      }
      return spliceRange(parts, styles, span[0], span[1], replacement);
   }

   private static net.minecraft.network.chat.Component spliceRange(List<String> parts, List<net.minecraft.network.chat.Style> styles,
                                                                  int start, int end, String replacement) {
      net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.empty();
      int pos = 0;
      boolean inserted = false;

      for (int i = 0; i < parts.size(); ++i) {
         String s = parts.get(i);
         net.minecraft.network.chat.Style st = styles.get(i);
         int re = pos + s.length();
         int beforeEnd = Math.min(re, start);
         if (beforeEnd > pos) {
            out.append(net.minecraft.network.chat.Component.literal(s.substring(0, beforeEnd - pos)).setStyle(st));
         }

         if (!inserted && start >= pos && start < re) {
            out.append(net.minecraft.network.chat.Component.literal(replacement).setStyle(replacementStyle(st)));
            inserted = true;
         }

         int afterStart = Math.max(pos, end);
         if (re > afterStart) {
            out.append(net.minecraft.network.chat.Component.literal(s.substring(afterStart - pos)).setStyle(st));
         }

         pos = re;
      }

      if (!inserted) {
         out.append(net.minecraft.network.chat.Component.literal(replacement).setStyle(replacementStyle(
               styles.isEmpty() ? net.minecraft.network.chat.Style.EMPTY : styles.get(styles.size() - 1))));
      }

      return out;
   }

   /** Keep Donut colors but render ASCII digits in the default font (not icon glyphs). */
   private static net.minecraft.network.chat.Style replacementStyle(net.minecraft.network.chat.Style from) {
      net.minecraft.network.chat.Style out = net.minecraft.network.chat.Style.EMPTY;
      if (from.getColor() != null) {
         out = out.withColor(from.getColor());
      }
      if (from.isBold()) {
         out = out.withBold(true);
      }
      if (from.isItalic()) {
         out = out.withItalic(true);
      }
      if (from.isUnderlined()) {
         out = out.withUnderlined(true);
      }
      if (from.isStrikethrough()) {
         out = out.withStrikethrough(true);
      }
      if (from.isObfuscated()) {
         out = out.withObfuscated(true);
      }
      return out;
   }
}
