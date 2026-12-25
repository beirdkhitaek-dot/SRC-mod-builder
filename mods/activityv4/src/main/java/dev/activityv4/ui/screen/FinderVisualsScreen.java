package dev.activityv4.ui.screen;

import dev.activityv4.ExplorationInit;
import dev.activityv4.render.marker.FlightCircleRenderer;
import dev.activityv4.render.marker.MarkerStyleOption;
import dev.activityv4.ui.hud.HudBadge;
import dev.activityv4.ui.widget.DashboardStyle;
import dev.activityv4.ui.widget.ThemedButton;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

public final class FinderVisualsScreen
extends Screen {
    private final Screen parentScreen;
    private KeyBinding listeningBinding;
    private ButtonWidget menu;
    private ButtonWidget circle;
    private String statusMessage = "";
    private int selectedTab;
    private static final String[] TAB_NAMES = new String[]{"Finder", "General", "Spiral", "Waves", "Beam", "Ring", "Inner", "Colors", "Motion", "Details"};
    private static final int[][] TAB_OPTION_IDS = new int[][]{{20, 21, 22, 23, 24}, {25, 26, 27}, {1, 2, 3, 7, 8}, {9, 10, 11, 12, 4}, {6, 13, 14, 15, 16}, {0, 5, 17, 18, 19}, {28, 29, 30, 31, 32}, {33, 34, 35, 36, 37}, {38, 39, 40, 41, 42}, {43, 44, 45, 46, 47}};
    private static final MarkerStyleOption[] VISUAL_OPTIONS = new MarkerStyleOption[]{MarkerStyleOption.STROKE, MarkerStyleOption.TURNS, MarkerStyleOption.WAVES, MarkerStyleOption.BAND, MarkerStyleOption.RATE, MarkerStyleOption.RANGE, MarkerStyleOption.BEAM, MarkerStyleOption.CORE, MarkerStyleOption.HEIGHT, MarkerStyleOption.GLOW, MarkerStyleOption.EDGE, MarkerStyleOption.TICKS, MarkerStyleOption.LENGTH, MarkerStyleOption.MODE, MarkerStyleOption.NOHOLES, MarkerStyleOption.ALPHA, MarkerStyleOption.TRACERS, MarkerStyleOption.TRACEALPHA, MarkerStyleOption.CHAT, MarkerStyleOption.TOAST, MarkerStyleOption.SOUND, MarkerStyleOption.INNER, MarkerStyleOption.SIZE, MarkerStyleOption.WIDTH, MarkerStyleOption.BORDER, MarkerStyleOption.INK, MarkerStyleOption.OUT_RGB, MarkerStyleOption.IN_RGB, MarkerStyleOption.COIL_RGB, MarkerStyleOption.WAVE_RGB, MarkerStyleOption.BEAM_RGB, MarkerStyleOption.STRANDS, MarkerStyleOption.REVERSE, MarkerStyleOption.INWARD, MarkerStyleOption.PULSE, MarkerStyleOption.TEMPO, MarkerStyleOption.OUT_INK, MarkerStyleOption.COIL_INK, MarkerStyleOption.TICK_WIDTH, MarkerStyleOption.TRACE_WIDTH, MarkerStyleOption.TRACE_RGB};

    private static String describeOption(int optionId) {
        return switch (optionId) {
            case 0 -> {
                int radiusBlocks = FlightCircleRenderer.radius;
                yield "Radius   " + radiusBlocks + " blocks";
            }
            case 1 -> {
                int heightBlocks = FlightCircleRenderer.spiralHeight;
                yield "Height   " + heightBlocks + " blocks";
            }
            case 2 -> {
                double spiralGap = (double)FlightCircleRenderer.spiralWidth / 10.0;
                yield "Spiral gap   " + spiralGap + " blocks";
            }
            case 3 -> {
                double rotationSpeed = FlightCircleRenderer.spiralSpeed;
                yield "Rotation   " + rotationSpeed + "x";
            }
            case 4 -> {
                int waveOpacity = FlightCircleRenderer.rippleOpacity;
                yield "Wave opacity   " + waveOpacity + "%";
            }
            case 5 -> {
                double ringBand = FlightCircleRenderer.ringWidth;
                yield "Ring band   " + ringBand + " blocks";
            }
            case 6 -> {
                double beamDiameter = FlightCircleRenderer.beamWidth;
                yield "Diameter   " + beamDiameter + " blocks";
            }
            default -> {
                String optionValue = VISUAL_OPTIONS[optionId - 7].display();
                String optionLabel = FinderVisualsScreen.VISUAL_OPTIONS[optionId - 7].label;
                yield optionLabel + "   " + optionValue;
            }
        };
    }

    private FinderVisualsScreen(Screen parent) {
        super(Text.literal("Activity V4"));
        this.parentScreen = parent;
    }

    public static void open(Screen parent, int menuTabIndex) {
        if (menuTabIndex == 4) {
            MinecraftClient.getInstance().setScreen(new FinderVisualsScreen(parent));
        }
    }

    static Path path() {
        return ExplorationInit.settingsFile().resolveSibling("activity-v4-radius.txt");
    }

    static int clamp(int requestedRadius) {
        return Math.clamp((long)requestedRadius, 2, 32);
    }

    public static void loadRadius() {
        HudBadge.register();
        FinderVisualsScreen.loadVisuals();
        try {
            if (Files.isRegularFile(FinderVisualsScreen.path())) {
                FlightCircleRenderer.radius = FinderVisualsScreen.clamp(Integer.parseInt(Files.readString(FinderVisualsScreen.path()).trim()));
            }
        }
        catch (Exception failure) {
            FlightCircleRenderer.radius = 8;
        }
    }

    static Path visualPath() {
        return FinderVisualsScreen.path().resolveSibling("activity-v4-visuals.properties");
    }

    static void loadVisuals() {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(FinderVisualsScreen.visualPath());){
            properties.load(input);
            double ringWidth = Double.parseDouble(properties.getProperty("ringWidth", "0.5"));
            if (!properties.containsKey("slimLayout") && properties.containsKey("ringWidth")) {
                ringWidth *= 0.25;
            }
            FlightCircleRenderer.ringWidth = Double.isFinite(ringWidth) ? Math.clamp(ringWidth, 0.25, 4.0) : 0.5;
            double beamWidth = Double.parseDouble(properties.getProperty("beamWidth", "1.5"));
            if (!properties.containsKey("slimLayout") && properties.containsKey("beamWidth")) {
                beamWidth *= 0.5;
            }
            FlightCircleRenderer.beamWidth = Double.isFinite(beamWidth) ? Math.clamp(beamWidth, 0.5, 8.0) : 1.5;
            FlightCircleRenderer.spiralHeight = Math.clamp((long)Integer.parseInt(properties.getProperty("height", "40")), 4, 80);
            FlightCircleRenderer.spiralWidth = Math.clamp((long)Integer.parseInt(properties.getProperty("width", "25")), 1, 60);
            if (!properties.containsKey("largeSpiral")) {
                FlightCircleRenderer.spiralHeight = Math.max(40, FlightCircleRenderer.spiralHeight);
                FlightCircleRenderer.spiralWidth = Math.max(25, FlightCircleRenderer.spiralWidth);
            }
            FlightCircleRenderer.rippleOpacity = Math.clamp((long)Integer.parseInt(properties.getProperty("opacity", "50")), 0, 100);
            double spinSpeed = Double.parseDouble(properties.getProperty("speed", "1"));
            FlightCircleRenderer.spiralSpeed = Double.isFinite(spinSpeed) ? Math.clamp(spinSpeed, 0.25, 3.0) : 1.0;
        }
        catch (Exception ignored) {
            // Ignored.
        }
        MarkerStyleOption.load(properties, FlightCircleRenderer.ringWidth);
    }

    void saveVisuals() {
        try {
            Properties properties = new Properties();
            MarkerStyleOption.save(properties);
            properties.setProperty("largeSpiral", "true");
            properties.setProperty("slimLayout", "true");
            double ringWidth = FlightCircleRenderer.ringWidth;
            properties.setProperty("ringWidth", "" + ringWidth);
            double beamWidth = FlightCircleRenderer.beamWidth;
            properties.setProperty("beamWidth", "" + beamWidth);
            int spiralHeight = FlightCircleRenderer.spiralHeight;
            properties.setProperty("height", "" + spiralHeight);
            int spiralWidth = FlightCircleRenderer.spiralWidth;
            properties.setProperty("width", "" + spiralWidth);
            int waveOpacity = FlightCircleRenderer.rippleOpacity;
            properties.setProperty("opacity", "" + waveOpacity);
            double spinSpeed = FlightCircleRenderer.spiralSpeed;
            properties.setProperty("speed", "" + spinSpeed);
            try (OutputStream output = Files.newOutputStream(FinderVisualsScreen.visualPath());){
                properties.store(output, "Activity V4 visual settings");
            }
            this.statusMessage = "";
        }
        catch (Exception failure) {
            this.statusMessage = "Could not save visual settings";
        }
    }

    void adjust(int optionId, int direction) {
        switch (optionId) {
            default: {
                VISUAL_OPTIONS[optionId - 7].adjust(direction);
                break;
            }
            case 5: {
                FlightCircleRenderer.ringWidth = Math.clamp(FlightCircleRenderer.ringWidth + (double)direction * 0.25, 0.25, 4.0);
                break;
            }
            case 6: {
                FlightCircleRenderer.beamWidth = Math.clamp(FlightCircleRenderer.beamWidth + (double)direction * 0.5, 0.5, 8.0);
                break;
            }
            case 0: {
                this.size(direction);
                break;
            }
            case 1: {
                FlightCircleRenderer.spiralHeight = Math.clamp((long)(FlightCircleRenderer.spiralHeight + direction * 2), 4, 80);
                break;
            }
            case 2: {
                FlightCircleRenderer.spiralWidth = Math.clamp((long)(FlightCircleRenderer.spiralWidth + direction), 1, 60);
                break;
            }
            case 3: {
                FlightCircleRenderer.spiralSpeed = Math.clamp(FlightCircleRenderer.spiralSpeed + (double)direction * 0.25, 0.25, 3.0);
                break;
            }
            case 4: {
                FlightCircleRenderer.rippleOpacity = Math.clamp((long)(FlightCircleRenderer.rippleOpacity + direction * 5), 0, 100);
            }
        }
        if (optionId != 0) {
            this.saveVisuals();
        }
    }

    void size(int delta) {
        FlightCircleRenderer.radius = FinderVisualsScreen.clamp(FlightCircleRenderer.radius + delta);
        try {
            Files.writeString(FinderVisualsScreen.path(), (CharSequence)Integer.toString(FlightCircleRenderer.radius));
            this.statusMessage = "";
        }
        catch (Exception failure) {
            this.statusMessage = "Could not save circle size";
        }
    }

    ButtonWidget button(int x, int y, int width, String label, Runnable onPress) {
        return this.addDrawableChild(new ThemedButton(x, y, width, label, onPress));
    }

    @Override
    protected void init() {
        int centreX = this.width / 2;
        int centreY = this.height / 2;
        if (this.selectedTab == 0) {
            this.button(centreX + 36, centreY - 115, 96, MarkerStyleOption.ENHANCED.get() == 1 ? "Enhanced" : "Classic", () -> {
                MarkerStyleOption.ENHANCED.adjust(MarkerStyleOption.ENHANCED.get() == 1 ? -1 : 1);
                this.saveVisuals();
                this.clearChildren();
                this.init();
            });
        }
        if (this.selectedTab == 1) {
            this.menu = this.button(centreX - 132, centreY + 38, 264, "", () -> this.listen(FlightCircleRenderer.menuKey));
            this.circle = this.button(centreX - 132, centreY + 62, 264, "", () -> this.listen(FlightCircleRenderer.testKey));
        }
        for (int tab = 0; tab < TAB_NAMES.length; ++tab) {
            int clickedTab = tab;
            this.button(centreX - 132 + tab % 5 * 54, centreY - 90 + tab / 5 * 27, 48, TAB_NAMES[tab], () -> {
                this.listeningBinding = null;
                this.statusMessage = "";
                this.selectedTab = clickedTab;
                this.clearChildren();
                this.init();
            });
        }
        for (int row = 0; row < TAB_OPTION_IDS[this.selectedTab].length; ++row) {
            int optionId = TAB_OPTION_IDS[this.selectedTab][row];
            int rowY = centreY - 34 + row * 24;
            this.button(centreX + 66, rowY, 28, "-", () -> this.adjust(optionId, -1));
            this.button(centreX + 104, rowY, 28, "+", () -> this.adjust(optionId, 1));
        }
        this.button(centreX - 132, centreY + 91, 129, "Dashboard", this::close);
        this.button(centreX + 3, centreY + 91, 129, "Done", () -> this.client.setScreen(null));
        this.refresh();
    }

    void listen(KeyBinding binding) {
        this.listeningBinding = binding;
        this.statusMessage = "Press a key or Esc to cancel";
        this.refresh();
    }

    void refresh() {
        if (this.selectedTab != 1) {
            return;
        }
        this.label(this.menu, "Menu", FlightCircleRenderer.menuKey);
        this.label(this.circle, "Circle", FlightCircleRenderer.testKey);
    }

    void label(ButtonWidget keyButton, String caption, KeyBinding binding) {
        String keyName = this.listeningBinding == binding ? "..." : binding.getBoundKeyLocalizedText().getString();
        String captionText = caption;
        keyButton.setMessage(Text.literal(captionText + "  :  " + keyName));
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (this.listeningBinding == null) {
            return super.keyPressed(input);
        }
        if (input.key() != 256) {
            KeyBinding otherBinding;
            if (input.key() < 0) {
                return true;
            }
            KeyBinding keyBinding = otherBinding = this.listeningBinding == FlightCircleRenderer.menuKey ? FlightCircleRenderer.testKey : FlightCircleRenderer.menuKey;
            if (otherBinding.matchesKey(input)) {
                this.statusMessage = "Choose a different key";
                return true;
            }
            this.listeningBinding.setBoundKey(InputUtil.fromKeyCode(input));
            KeyBinding.updateKeysByCode();
            this.client.options.write();
        }
        this.listeningBinding = null;
        this.statusMessage = "";
        this.refresh();
        return true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        int centreX = this.width / 2;
        int centreY = this.height / 2;
        DashboardStyle.round(context, centreX - 144, centreY - 118, 288, 236, 12, -13290183);
        DashboardStyle.round(context, centreX - 143, centreY - 117, 286, 234, 11, -15724526);
        if (this.statusMessage.isEmpty()) {
            String tabName = TAB_NAMES[this.selectedTab];
            ThemedButton.drawLeftAligned(context, this.textRenderer, "Activity V4    /    " + tabName, centreX - 130, centreY - 108, -328966);
        }
        int underlineX = centreX - 132 + this.selectedTab % 5 * 54;
        int underlineY = centreY - 69 + this.selectedTab / 5 * 27;
        context.fill(underlineX + 3, underlineY, underlineX + 45, underlineY + 2, -31712);
        for (int row = 0; row < TAB_OPTION_IDS[this.selectedTab].length; ++row) {
            int rowY = centreY - 34 + row * 24;
            DashboardStyle.round(context, centreX - 132, rowY, 188, 20, 5, -15132388);
            int optionId = TAB_OPTION_IDS[this.selectedTab][row];
            if (optionId >= 7 && VISUAL_OPTIONS[optionId - 7].isColor()) {
                DashboardStyle.round(context, centreX + 37, rowY + 5, 10, 10, 4, VISUAL_OPTIONS[optionId - 7].swatch());
            }
            ThemedButton.drawLeftAligned(context, this.textRenderer, FinderVisualsScreen.describeOption(optionId), centreX - 124, rowY + 6, -1118481);
        }
        if (!this.statusMessage.isEmpty()) {
            DashboardStyle.round(context, centreX - 132, centreY - 114, 264, 20, 4, -15132388);
            ThemedButton.drawCentered(context, this.textRenderer, this.statusMessage, centreX, centreY - 108, -21403);
        }
        super.render(context, mouseX, mouseY, deltaTicks);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        this.client.setScreen(this.parentScreen);
    }
}
