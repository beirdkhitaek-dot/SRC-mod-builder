package dev.ferroe.module.modules.donut.dig;

/** Cross-section for tunnel mining: 1×1 (standing forward bore) or 2×1 (walkable). */
public enum TunnelBoreSize {
   /** One block wide × one block tall — walk upright, look straight. */
   ONE_BY_ONE("1x1", false),
   /** One block wide × two blocks tall — standard walkable tunnel. */
   TWO_BY_ONE("2x1", true);

   private final String label;
   private final boolean twoHigh;

   TunnelBoreSize(String label, boolean twoHigh) {
      this.label = label;
      this.twoHigh = twoHigh;
   }

   public String label() {
      return label;
   }

   public boolean twoHigh() {
      return twoHigh;
   }

   public static TunnelBoreSize fromMode(String mode) {
      if (mode != null && mode.equalsIgnoreCase(TWO_BY_ONE.label)) {
         return TWO_BY_ONE;
      }
      return ONE_BY_ONE;
   }

   public static String[] modeLabels() {
      return new String[]{ONE_BY_ONE.label, TWO_BY_ONE.label};
   }
}
