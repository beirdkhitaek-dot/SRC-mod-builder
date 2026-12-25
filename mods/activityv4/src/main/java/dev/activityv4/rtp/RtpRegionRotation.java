package dev.activityv4.rtp;

import dev.activityv4.module.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RtpRegionRotation {
    private static final String[] REGION_NAMES = new String[]{"NA West", "NA East", "EU Central", "EU West", "Oceania", "Asia"};
    private static final String[][] REGION_ALIASES = new String[][]{{"nawest", "northamericawest"}, {"naeast", "northamericaeast"}, {"eucentral", "europecentral"}, {"euwest", "europewest"}, {"oceania", "oceanic", "oce"}, {"asia"}};
    private static final BooleanSetting[] REGION_TOGGLES = new BooleanSetting[REGION_NAMES.length];
    private static int rotationIndex;

    private RtpRegionRotation() {
    }

    public static void register(BooleanSetting toggle, int regionIndex) {
        RtpRegionRotation.REGION_TOGGLES[regionIndex] = toggle;
    }

    private static List<Integer> enabledRegions() {
        ArrayList<Integer> enabled = new ArrayList<Integer>();
        for (int index = 0; index < REGION_TOGGLES.length; ++index) {
            if (REGION_TOGGLES[index] == null || !Boolean.TRUE.equals(REGION_TOGGLES[index].get())) continue;
            enabled.add(index);
        }
        return enabled;
    }

    private static String normalizeName(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static boolean matches(String itemName) {
        List<Integer> enabledIndices = RtpRegionRotation.enabledRegions();
        if (enabledIndices.isEmpty()) {
            return false;
        }
        int currentRegion = enabledIndices.get(Math.floorMod(rotationIndex, enabledIndices.size()));
        String normalizedName = RtpRegionRotation.normalizeName(itemName);
        if (normalizedName.isEmpty()) {
            return false;
        }
        for (String alias : REGION_ALIASES[currentRegion]) {
            if (!normalizedName.contains(alias)) continue;
            return true;
        }
        return false;
    }

    public static void picked() {
        ++rotationIndex;
    }
}
