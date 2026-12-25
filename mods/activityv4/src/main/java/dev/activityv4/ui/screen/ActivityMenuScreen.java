package dev.activityv4.ui.screen;

import dev.activityv4.ExplorationInit;
import dev.activityv4.debug.DebugBase;
import dev.activityv4.module.Module;
import dev.activityv4.module.setting.ActionSetting;
import dev.activityv4.module.setting.ModeSetting;
import dev.activityv4.module.setting.Setting;
import dev.activityv4.ui.widget.DashboardStyle;
import dev.activityv4.ui.widget.PetalShapes;
import dev.activityv4.ui.widget.ThemedButton;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ActivityMenuScreen
extends Screen {
    private boolean radialMenu = true;
    private int radialLeft;
    private int radialTop;
    private int radialSize;
    private static final String[] PETAL_LABELS = new String[]{"Activity V4", "Markers", "Auto RTP", "Activity Debug", "Settings"};
    private static final int[] PETAL_CENTERS_X = new int[]{183, 183, 73, 73, 128};
    private static final int[] PETAL_CENTERS_Y = new int[]{73, 183, 183, 73, 128};
    private boolean pinpoint;
    private int page;
    private Setting<?> editing;
    private String errorMessage = "";
    private TextFieldWidget valueField;
    private String selectedSection = "All settings";
    private int sidebarWidth;
    private int count;
    private int left;
    private int top;
    private int panelWidth;
    private int height;
    private static final int HEADING_TEXT_COLOR = -1247496;
    private static final int PALE_BLUE_COLOR = -2889985;
    private int pageCount;
    private static final Identifier PANE_TEXTURE = Identifier.of("activity_v4", "textures/gui/pane.png");
    private static final Identifier HEADER_TEXTURE = Identifier.of("activity_v4", "textures/gui/header.png");

    void enter(int tabIndex) {
        this.pinpoint = true;
        this.radialMenu = false;
        if (tabIndex == 0) {
            this.pinpoint = true;
        } else if (tabIndex == 3) {
            this.pinpoint = false;
        }
        this.editing = null;
        this.errorMessage = "";
        this.page = 0;
        this.selectedSection = tabIndex == 1 ? "Markers" : (tabIndex == 2 ? "Auto RTP" : "All settings");
        this.rebuildMenu();
        FinderVisualsScreen.open(this, tabIndex);
    }

    private void openDashboard() {
        HomeMenuScreen.home();
    }

    ActivityMenuScreen() {
        super(net.minecraft.text.Text.literal("Activity V4"));
    }

    Module module() {
        return this.pinpoint ? ExplorationInit.pinpoint : ExplorationInit.sightings;
    }

    private static void round(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        if (width < 1 || height < 1) {
            return;
        }
        int cornerRadius = Math.min(radius, Math.min(width, height) / 2);
        if (cornerRadius == 0) {
            context.fill(x, y, x + width, y + height, color);
            return;
        }
        int previousInset = -1;
        int bandStartRow = 0;
        for (int row = 0; row <= cornerRadius; ++row) {
            int inset;
            double distanceFromCornerCentre = (double)(cornerRadius - row) - 0.5;
            inset = row == cornerRadius ? 0 : (int)Math.round((double)cornerRadius - Math.sqrt((double)(cornerRadius * cornerRadius) - distanceFromCornerCentre * distanceFromCornerCentre));
            if (inset == previousInset) continue;
            if (previousInset >= 0 && previousInset != 0) {
                context.fill(x + previousInset, y + bandStartRow, x + width - previousInset, y + row, color);
                context.fill(x + previousInset, y + height - row, x + width - previousInset, y + height - bandStartRow, color);
            }
            previousInset = inset;
            bandStartRow = row;
        }
        context.fill(x, y + bandStartRow, x + width, y + height - bandStartRow, color);
    }

    private void addPillButton(int x, int y, int width, String label, String valueText, String tooltipText, boolean selected, Runnable onPress) {
        this.addDrawableChild(new PillButton(x, y, width, 18, label, valueText, tooltipText, selected, onPress));
    }

    private void rebuildMenu() {
        this.clearChildren();
        this.init();
    }

    private void tab(boolean showPinpoint) {
        this.radialMenu = false;
        this.pinpoint = showPinpoint;
        this.editing = null;
        this.selectedSection = "All settings";
        this.page = 0;
        this.errorMessage = "";
        this.rebuildMenu();
    }

    private String section(Setting<?> setting) {
        String moduleSection;
        if (!this.pinpoint) {
            return DebugBase.group(setting.getName());
        }
        String lowerName = setting.getName().toLowerCase(Locale.ROOT);
        if (lowerName.contains("rtp") || lowerName.equals("menu item") || lowerName.equals("scan time")) {
            return "Auto RTP";
        }
        if (lowerName.equals("chat") || lowerName.equals("pop-up") || lowerName.equals("pop up")) {
            return "Alerts";
        }
        if (Set.of("min age", "min signs", "memory").contains(lowerName)) {
            return "Detection";
        }
        if (this.pinpoint && (moduleSection = ExplorationInit.pinpoint.section(setting.getName())) != null && !moduleSection.isBlank() && !moduleSection.equalsIgnoreCase("general")) {
            return moduleSection.equalsIgnoreCase("render") ? "Markers" : moduleSection;
        }
        return this.pinpoint ? "Detection" : "Markers";
    }

    @Override
    protected void init() {
        if (this.radialMenu) {
            this.radialSize = Math.min(292, Math.min(this.width - 14, super.height - 12));
            this.radialLeft = (this.width - this.radialSize) / 2;
            this.radialTop = (super.height - this.radialSize) / 2;
            for (int petal = 0; petal < 5; ++petal) {
                this.addDrawableChild(new RadialPetalButton(this, petal));
            }
            DraggableScreens.layout(this);
            return;
        }
        this.panelWidth = Math.min(372, this.width - 16);
        this.height = Math.min(232, super.height - 16);
        this.left = (this.width - this.panelWidth) / 2;
        this.top = (super.height - this.height) / 2;
        this.sidebarWidth = Math.min(112, this.panelWidth / 3);
        int contentX = this.left + this.sidebarWidth + 8;
        int contentWidth = this.panelWidth - this.sidebarWidth - 18;
        this.addPillButton(this.left + 8, this.top + 9, this.sidebarWidth - 14, "Dashboard", "", "Open radial menu", false, this::openDashboard);
        int toggleX = this.left + this.panelWidth - 49;
        String moduleTitle = this.pinpoint ? "Activity V4" : "Activity Debug";
        this.addPillButton(toggleX, this.top + 9, 42, this.module().isEnabled() ? "On" : "Off", "", "Toggle " + moduleTitle, this.module().isEnabled(), () -> {
            this.module().toggle();
            this.rebuildMenu();
        });
        int moduleTabWidth = Math.min(61, (this.panelWidth - this.sidebarWidth - 60) / 2);
        this.addPillButton(contentX, this.top + 9, moduleTabWidth, "Activity Debug", "", "Grass and kelp changes", !this.pinpoint, () -> this.tab(false));
        this.addPillButton(contentX + moduleTabWidth + 2, this.top + 9, moduleTabWidth, "Activity V4", "", "Player activity and area estimates", this.pinpoint, () -> this.tab(true));
        LinkedHashMap<String, List> settingsBySection = new LinkedHashMap<String, List>();
        List<Setting<?>> allSettings = this.module().getSettings();
        settingsBySection.put("All settings", allSettings);
        for (Setting<?> groupedSetting : allSettings) {
            settingsBySection.computeIfAbsent(this.section(groupedSetting), sectionKey -> new ArrayList()).add(groupedSetting);
        }
        if (!settingsBySection.containsKey(this.selectedSection)) {
            this.selectedSection = "All settings";
        }
        int sectionSpacing = Math.min(18, Math.max(11, (this.height - 54) / settingsBySection.size()));
        int sectionIndex = 0;
        for (Map.Entry sectionEntry : settingsBySection.entrySet()) {
            String computedSectionLabel;
            String sectionName;
            switch (sectionName = (String)sectionEntry.getKey()) {
                case "Location evidence": {
                    computedSectionLabel = "Evidence";
                    break;
                }
                case "Mob return survey": {
                    computedSectionLabel = "Return survey";
                    break;
                }
                default: {
                    computedSectionLabel = sectionName;
                }
            }
            String sectionLabel = computedSectionLabel;
            this.addDrawableChild(new PillButton(this.left + 8, this.top + 48 + sectionIndex++ * sectionSpacing, this.sidebarWidth - 12, sectionSpacing - 1, sectionLabel, String.valueOf(((List)sectionEntry.getValue()).size()), sectionName, sectionName.equals(this.selectedSection), () -> {
                this.selectedSection = sectionName;
                this.editing = null;
                this.page = 0;
                this.errorMessage = "";
                this.rebuildMenu();
            }));
        }
        ArrayList sectionSettings = new ArrayList((Collection)settingsBySection.get(this.selectedSection));
        this.count = sectionSettings.size();
        if (this.editing != null) {
            this.valueField = this.addDrawableChild(new TextFieldWidget(this.client.textRenderer, contentX, this.top + 65, contentWidth, 20, net.minecraft.text.Text.literal(this.editing.getName())));
            this.valueField.setMaxLength(4096);
            this.valueField.setText(String.valueOf(this.editing.get()));
            this.addPillButton(contentX, this.top + 93, 50, "Save", "", "Apply value", true, () -> this.apply(this.editing, this.valueField.getText()));
            this.addPillButton(contentX + 54, this.top + 93, 55, "Cancel", "", "", false, () -> {
                this.editing = null;
                this.errorMessage = "";
                this.rebuildMenu();
            });
            DraggableScreens.layout(this);
            return;
        }
        int rowsPerPage = Math.max(1, (this.height - 77) / 19);
        int totalPages = Math.max(1, (this.count + rowsPerPage - 1) / rowsPerPage);
        this.page = Math.min(this.page, totalPages - 1);
        for (int settingIndex = this.page * rowsPerPage; settingIndex < Math.min(this.count, (this.page + 1) * rowsPerPage); ++settingIndex) {
            Double decimalValue;
            Boolean enabled;
            Setting rowSetting = (Setting)sectionSettings.get(settingIndex);
            Object currentValue = rowSetting.get();
            String displayValue = currentValue instanceof Boolean ? ((enabled = (Boolean)currentValue).booleanValue() ? "On" : "Off") : String.valueOf(currentValue);
            if (currentValue instanceof Double && (decimalValue = (Double)currentValue) == Math.rint(decimalValue)) {
                displayValue = Long.toString(decimalValue.longValue());
            }
            this.addPillButton(contentX, this.top + 53 + 19 * (settingIndex - this.page * rowsPerPage), contentWidth, rowSetting.getName().replaceAll("(?i)rtp", "RTP"), displayValue, rowSetting.getDescription(), Boolean.TRUE.equals(currentValue), () -> this.choose(rowSetting));
        }
        int pagerY = this.top + this.height - 21;
        if (this.page > 0) {
            this.addPillButton(contentX, pagerY, 64, "Previous", "", "Previous page", false, () -> {
                --this.page;
                this.rebuildMenu();
            });
        }
        if (this.page + 1 < totalPages) {
            this.addPillButton(contentX + contentWidth - 40, pagerY, 40, "Next", "", "Next page", false, () -> {
                ++this.page;
                this.rebuildMenu();
            });
        }
        this.pageCount = totalPages;
        DraggableScreens.layout(this);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!this.radialMenu && this.editing == null && mouseX >= (double)(this.left + this.sidebarWidth) && mouseX < (double)(this.left + this.panelWidth) && mouseY >= (double)this.top && mouseY < (double)(this.top + this.height) && verticalAmount != 0.0) {
            int scrolledPage = Math.clamp((long)(this.page + (verticalAmount < 0.0 ? 1 : -1)), 0, this.pageCount - 1);
            if (scrolledPage != this.page) {
                this.page = scrolledPage;
                this.rebuildMenu();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void choose(Setting<?> setting) {
        if (setting instanceof ActionSetting) {
            ActionSetting action = (ActionSetting)setting;
            action.run();
            this.rebuildMenu();
            return;
        }
        Object currentValue = setting.get();
        if (currentValue instanceof Boolean) {
            Boolean flag = (Boolean)currentValue;
            this.apply(setting, String.valueOf(flag == false));
            return;
        }
        if (setting instanceof ModeSetting) {
            ModeSetting modeSetting = (ModeSetting)setting;
            List<String> modes = modeSetting.getModes();
            if (!modes.isEmpty()) {
                this.apply(setting, modes.get((modes.indexOf(modeSetting.get()) + 1) % modes.size()));
            }
            return;
        }
        this.editing = setting;
        this.errorMessage = "";
        this.rebuildMenu();
    }

    private void apply(Setting<?> setting, String rawValue) {
        try {
            ExplorationInit.applyValue(this.pinpoint ? "pinpoint" : "debug", setting, rawValue);
            this.editing = null;
            this.errorMessage = "";
            this.rebuildMenu();
        }
        catch (Exception failure) {
            String reason = failure.getMessage();
            this.errorMessage = "Could not save: " + reason;
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.client.world == null) {
            this.renderPanoramaBackground(context, deltaTicks);
        }
        this.applyBlur(context);
    }

    private void drawPanelFrame(DrawContext context) {
        DashboardStyle.panel(context, this.left, this.top, this.panelWidth, this.height, this.sidebarWidth);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.radialMenu) {
            super.render(context, mouseX, mouseY, deltaTicks);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, HEADER_TEXTURE, (this.width - 216) / 2, 8, 0.0f, 0.0f, 216, 28, 216, 28);
            return;
        }
        this.drawPanelFrame(context);
        int contentX = this.left + this.sidebarWidth + 8;
        DashboardStyle.separator(context, this.left + 8, this.top + 33, this.left + this.panelWidth - 8, this.top + 34, -14079699);
        DashboardStyle.separator(context, this.left + this.sidebarWidth, this.top + 40, this.left + this.sidebarWidth + 1, this.top + this.height - 9, -14079699);
        TextRenderer textRenderer = this.client.textRenderer;
        ThemedButton.drawLeftAligned(context, textRenderer, "MODULES", this.left + 13, this.top + 38, -2371610);
        ThemedButton.drawLeftAligned(context, textRenderer, textRenderer.trimToWidth(this.editing == null ? this.selectedSection : this.editing.getName(), this.panelWidth - this.sidebarWidth - 18), contentX + 4, this.top + 39, -1247496);
        if (!this.errorMessage.isBlank()) {
            ThemedButton.drawLeftAligned(context, textRenderer, textRenderer.trimToWidth(this.errorMessage, this.panelWidth - this.sidebarWidth - 16), contentX, this.top + this.height - 17, -19035);
        } else if (this.editing == null && this.pageCount > 1) {
            int totalPages = this.pageCount;
            int currentPage = this.page + 1;
            String pageLabel = currentPage + " / " + totalPages;
            ThemedButton.drawLeftAligned(context, textRenderer, pageLabel, contentX + (this.panelWidth - this.sidebarWidth - 18 - textRenderer.getWidth(pageLabel)) / 2, this.top + this.height - 16, -3217946);
        }
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HEADER_TEXTURE, (this.width - 216) / 2, 8, 0.0f, 0.0f, 216, 28, 216, 28);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private final class PillButton
    extends ButtonWidget {
        final String label;
        final String value;
        final boolean selected;

        PillButton(int x, int y, int width, int height, String label, String valueText, String tooltipText, boolean selected, Runnable onPress) {
            super(x, y, width, height, net.minecraft.text.Text.literal(label + (valueText.isBlank() ? "" : " " + valueText)), pressedButton -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.value = valueText;
            this.selected = selected;
            if (!tooltipText.isBlank()) {
                this.setTooltip(Tooltip.of(net.minecraft.text.Text.literal(tooltipText)));
            }
        }

        @Override
        protected void drawIcon(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
            DashboardStyle.pill(context, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.label, this.value, this.selected, this.isSelected());
        }
    }

    private static final class RadialPetalButton
    extends ButtonWidget {
        final ActivityMenuScreen screen;
        final int slot;
        final Shape shape;
        final Identifier normal;
        final Identifier highlight;
        private float hoverProgress;
        private long lastFrameNanos;

        RadialPetalButton(ActivityMenuScreen owner, int petalIndex) {
            super(owner.radialLeft + (int)(PetalShapes.shape(petalIndex).getBounds2D().getMinX() * (double)owner.radialSize / 256.0), owner.radialTop + (int)(PetalShapes.shape(petalIndex).getBounds2D().getMinY() * (double)owner.radialSize / 256.0), (int)Math.ceil(PetalShapes.shape(petalIndex).getBounds2D().getWidth() * (double)owner.radialSize / 256.0), (int)Math.ceil(PetalShapes.shape(petalIndex).getBounds2D().getHeight() * (double)owner.radialSize / 256.0), net.minecraft.text.Text.literal(PETAL_LABELS[petalIndex]), pressedButton -> owner.enter(petalIndex), DEFAULT_NARRATION_SUPPLIER);
            String texturePrefix;
            this.screen = owner;
            this.slot = petalIndex;
            this.shape = PetalShapes.shape(petalIndex);
            int petalNumber = petalIndex;
            String normalPrefix = texturePrefix = "textures/gui/petal" + petalNumber + "_";
            this.normal = Identifier.of("activity_v4", normalPrefix + "0.png");
            String highlightPrefix = texturePrefix;
            this.highlight = Identifier.of("activity_v4", highlightPrefix + "1.png");
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return this.shape.contains((mouseX - (double)this.screen.radialLeft) * 256.0 / (double)this.screen.radialSize, (mouseY - (double)this.screen.radialTop) * 256.0 / (double)this.screen.radialSize);
        }

        @Override
        protected void drawIcon(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
            int size = this.screen.radialSize;
            boolean hovered = this.isMouseOver(mouseX, mouseY) || this.isFocused();
            long nowNanos = System.nanoTime();
            float elapsedSeconds = this.lastFrameNanos == 0L ? 0.0f : Math.min(0.1f, (float)(nowNanos - this.lastFrameNanos) / 1.0E9f);
            this.lastFrameNanos = nowNanos;
            this.hoverProgress += (float)(1.0 - Math.exp(-elapsedSeconds * 14.0f)) * ((float)(hovered ? 1 : 0) - this.hoverProgress);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, this.normal, this.screen.radialLeft, this.screen.radialTop, 0.0f, 0.0f, size, size, size, size);
            int highlightAlpha = Math.round(this.hoverProgress * 255.0f);
            if (highlightAlpha > 0) {
                context.drawTexture(RenderPipelines.GUI_TEXTURED, this.highlight, this.screen.radialLeft, this.screen.radialTop, 0.0f, 0.0f, size, size, size, size, highlightAlpha << 24 | 0xFFFFFF);
            }
        }
    }
}
