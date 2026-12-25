package dev.activityv4.render.marker;

import java.util.Properties;

public enum MarkerStyleOption {
    ENHANCED("Enhanced", 1, 0, 1, 1, "bool"),
    MODE("Mode", 1, 1, 3, 1, ""),
    NOHOLES("No Holes", 0, 0, 1, 1, "bool"),
    ALPHA("Chunk Alpha", 200, 0, 255, 5, ""),
    TRACERS("Tracers", 1, 0, 1, 1, "bool"),
    TRACEALPHA("Tracers Alpha", 255, 0, 255, 5, ""),
    CHAT("Chat Notification", 1, 0, 1, 1, "bool"),
    TOAST("HUD Notification", 1, 0, 1, 1, "bool"),
    SOUND("Sound", 1, 0, 1, 1, "bool"),
    STROKE("Spiral thickness", 100, 0, 400, 25, "%"),
    TURNS("Turns", 3, 1, 8, 1, ""),
    WAVES("Wave count", 3, 0, 8, 1, ""),
    BAND("Wave thickness", 50, 5, 400, 5, ""),
    RATE("Wave speed", 100, 25, 300, 25, "%"),
    RANGE("Wave reach", 100, 20, 100, 5, "%"),
    BEAM("Beam opacity", 30, 0, 100, 5, "%"),
    CORE("Core thickness", 100, 0, 400, 25, "%"),
    HEIGHT("Beam height", 100, 10, 100, 5, "%"),
    GLOW("Line glow", 100, 0, 300, 25, "%"),
    EDGE("Outline thickness", 100, 0, 400, 25, "%"),
    TICKS("Tick count", -1, -1, 64, 1, ""),
    LENGTH("Tick length", 100, 25, 300, 25, "%"),
    INNER("Inner ring", 1, 0, 1, 1, "bool"),
    SIZE("Radius ratio", 40, 10, 80, 5, "%"),
    WIDTH("Band width", 100, 25, 250, 25, "%"),
    BORDER("Inner outline", 100, 0, 400, 25, "%"),
    INK("Inner opacity", 100, 0, 100, 5, "%"),
    OUT_RGB("Outer ring", 0, 0, 10, 1, "color"),
    IN_RGB("Inner ring", 0, 0, 10, 1, "color"),
    COIL_RGB("Spiral", 0, 0, 10, 1, "color"),
    WAVE_RGB("Waves", 0, 0, 10, 1, "color"),
    BEAM_RGB("Beam", 0, 0, 10, 1, "color"),
    STRANDS("Spiral strands", 2, 1, 4, 1, ""),
    REVERSE("Reverse spiral", 0, 0, 1, 1, "bool"),
    INWARD("Inward waves", 0, 0, 1, 1, "bool"),
    PULSE("Inner pulse", 0, 0, 25, 5, "%"),
    TEMPO("Pulse speed", 100, 25, 300, 25, "%"),
    OUT_INK("Outer opacity", 100, 0, 100, 5, "%"),
    COIL_INK("Spiral opacity", 100, 0, 100, 5, "%"),
    TICK_WIDTH("Tick thickness", 100, 0, 300, 25, "%"),
    TRACE_WIDTH("Tracer thickness", 100, 25, 300, 25, "%"),
    TRACE_RGB("Tracer", 0, 0, 10, 1, "color");

    private static final String[] NAMES;
    private static final int[] RGB;
    public final String label;
    private final int initial;
    private final int min;
    private final int max;
    private final int step;
    private final String unit;
    private int value;

    public int rgb(int originalColor) {
        return this.value == 0 ? originalColor : RGB[this.value];
    }

    public boolean isColor() {
        return this.unit.equals("color");
    }

    public int swatch() {
        int originalSwatch = this == OUT_RGB ? 16760146 : (this == IN_RGB ? 16742172 : (this == COIL_RGB ? 16766840 : (this == WAVE_RGB ? 16747056 : 16755781)));
        return 0xFF000000 | this.rgb(originalSwatch);
    }

    private MarkerStyleOption(String displayLabel, int defaultValue, int minimum, int maximum, int increment, String unitSuffix) {
        this.label = displayLabel;
        this.initial = this.value = defaultValue;
        this.min = minimum;
        this.max = maximum;
        this.step = increment;
        this.unit = unitSuffix;
    }

    public int get() {
        return this.value;
    }

    public double scale() {
        return (double)this.value / 100.0;
    }

    public void adjust(int direction) {
        this.value = Math.clamp((long)(this.value + this.step * direction), this.min, this.max);
    }

    public String display() {
        String displayText;
        if (this.isColor()) {
            return NAMES[this.value];
        }
        if (this == MODE) {
            int blockSpan = this.value + 2;
            int modeNumber = this.value;
            return modeNumber + "  (" + blockSpan + " blocks)";
        }
        if (this.unit.equals("bool")) {
            return this.value == 1 ? "On" : "Off";
        }
        if (this.value < 0) {
            return "Auto";
        }
        if (this.value == 0) {
            return "Off";
        }
        if (this == BAND) {
            double bandBlocks = this.scale();
            displayText = bandBlocks + " blocks";
        } else {
            String suffix = this.unit;
            int shownValue = this.value;
            displayText = shownValue + suffix;
        }
        return displayText;
    }

    public static void load(Properties properties, double legacyWaveWidth) {
        for (MarkerStyleOption option : MarkerStyleOption.values()) {
            option.value = option == BAND ? (int)Math.round(legacyWaveWidth * 100.0) : option.initial;
            try {
                option.value = Integer.parseInt(properties.getProperty(option.name()));
            }
            catch (NumberFormatException ignored) {
                // Ignored.
            }
            option.value = Math.clamp((long)option.value, option.min, option.max);
        }
    }

    public static void save(Properties properties) {
        for (MarkerStyleOption option : MarkerStyleOption.values()) {
            properties.setProperty(option.name(), Integer.toString(option.value));
        }
    }

    static {
        NAMES = new String[]{"Original", "Gold", "Orange", "Red", "Pink", "Violet", "Blue", "Cyan", "Mint", "Lime", "White"};
        RGB = new int[]{0, 16763715, 16740888, 16726092, 16734646, 11828479, 5474815, 3991295, 3735496, 11206469, 0xFFFFFF};
    }
}
