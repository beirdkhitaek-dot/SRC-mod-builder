package dev.activityv4.module.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.activityv4.ExplorationInit;
import dev.activityv4.feature.FeatureModule;
import dev.activityv4.feature.option.ChoiceOption;
import dev.activityv4.feature.option.ColorOption;
import dev.activityv4.feature.option.ConfigOption;
import dev.activityv4.feature.option.DecimalOption;
import dev.activityv4.feature.option.IntegerOption;
import dev.activityv4.feature.option.ListOption;
import dev.activityv4.feature.option.OptionGroup;
import dev.activityv4.feature.option.StringListOption;
import dev.activityv4.feature.option.TextOption;
import dev.activityv4.feature.option.ToggleOption;
import dev.activityv4.finder.ActivityFinderModule;
import dev.activityv4.finder.entityage.EntityAgePinpointer;
import dev.activityv4.finder.mob.MobHeadBearingTracker;
import dev.activityv4.module.Category;
import dev.activityv4.module.setting.ActionSetting;
import dev.activityv4.module.setting.BooleanSetting;
import dev.activityv4.module.setting.ModeSetting;
import dev.activityv4.module.setting.NumberSetting;
import dev.activityv4.module.setting.Setting;
import dev.activityv4.module.setting.TextSetting;
import dev.activityv4.ui.hud.PinpointProgressBadge;
import dev.activityv4.ui.notification.ExplorationNotifier;
import dev.activityv4.ui.theme.HudAccentColor;
import dev.activityv4.waypoint.WaypointSession;
import dev.activityv4.waypoint.WaypointStore;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.DrawContext;

public final class ExtensionModuleAdapter
extends HiddenClientModule {
    private final FeatureModule extensionModule;
    private final List<Runnable> syncActions = new ArrayList<Runnable>();
    private final List<ExtensionWidgets.CustomWidget> customWidgets = new ArrayList<ExtensionWidgets.CustomWidget>();
    private boolean changing;
    private final Map<String, String> sections = new HashMap<String, String>();
    private final Map<String, ConfigOption<?, ?>> sourceSettings = new HashMap();
    private String section;

    public ExtensionModuleAdapter(FeatureModule module) {
        super(ExtensionModuleAdapter.displayNameForModuleId(module.moduleId), module.summary, Category.DONUT);
        this.extensionModule = module;
        HashSet<String> usedNames = new HashSet<String>();
        for (OptionGroup settingGroup : module.optionRegistry.groups()) {
            this.section = ExtensionModuleAdapter.humanizeName(settingGroup.title);
            for (ConfigOption<?, ?> moduleSetting : settingGroup.options()) {
                String displayName = ExtensionModuleAdapter.humanizeName(moduleSetting.key);
                if (!usedNames.add(displayName)) {
                    String baseName = displayName;
                    String sectionName = this.section;
                    displayName = sectionName + " \u00b7 " + baseName;
                }
                String candidateName = displayName;
                if (!usedNames.add("unique:" + candidateName)) {
                    String duplicateName = displayName;
                    throw new IllegalStateException("Duplicate setting: " + duplicateName);
                }
                this.adapt(displayName, moduleSetting);
            }
        }
        if (module instanceof ActivityFinderModule) {
            ActivityFinderModule activityFinder = (ActivityFinderModule)module;
            this.add(new ActionSetting("Edit Pinpoint HUD", "Drag the Pinpoint card and scroll over it to resize.", () -> "Open HUD editor", () -> ExplorationInit.showChatMessage("Use .pb hud <x> <y> to move the Pinpoint HUD.")));
            this.sections.put("Edit Pinpoint HUD", "Pinpoint");
            activityFinder.activityv4SetPinpointPainter((drawContext, areaView) -> PinpointProgressBadge.render((DrawContext)drawContext, areaView, activityFinder.activityv4PinpointGuideEnabled()), HudAccentColor::hudAccent);
            this.add(new ActionSetting("Next Pinpoint Area", "Switch the automatic observation circle and guide to another potential find.", () -> "Next area", activityFinder::activityv4NextPinpointArea));
            this.sections.put("Next Pinpoint Area", "Pinpoint");
            this.add(new ActionSetting("Save Pinpoint Area", "Save the current entity-age estimate as a waypoint with unknown Y and its evidence details.", () -> "Save estimate", () -> {
                EntityAgePinpointer.PinpointView pinpointView = activityFinder.activityv4PinpointView();
                if (pinpointView == null) {
                    ExplorationNotifier.info(this.getName(), "No potential area to save.");
                    return;
                }
                WaypointSession waypointManager = ExplorationInit.waypoints();
                WaypointStore waypointStore = waypointManager.store();
                if (waypointStore == null) {
                    ExplorationNotifier.warn(this.getName(), waypointManager.status());
                    return;
                }
                long evidenceTime = pinpointView.evidenceAt();
                int progressPercent = pinpointView.progress();
                String statusText = pinpointView.status();
                WaypointStore.WaypointEvidence estimateWaypoint = new WaypointStore.WaypointEvidence("Entity-age estimate", waypointManager.dimension(), (int)Math.floor(pinpointView.centreX()), null, (int)Math.floor(pinpointView.centreZ()), "Activity V4 \u00b7 entity age", statusText + "; " + progressPercent + "% heuristic progress; evidence " + evidenceTime + "; player and base unconfirmed; Y unknown");
                try {
                    waypointStore.addEvidenceBatch(List.of(estimateWaypoint), false);
                    ExplorationNotifier.info(this.getName(), "Saved estimated area with unknown Y.");
                }
                catch (IOException saveError) {
                    String errorMessage = saveError.getMessage();
                    ExplorationNotifier.warn(this.getName(), "Could not save estimate: " + errorMessage);
                }
            }));
            this.sections.put("Save Pinpoint Area", "Pinpoint");
            this.add(new ActionSetting("Copy Finder Report", "Copy received positions, activity coordinates, evidence sources and enabled methods.", () -> "Copy report", () -> {
                this.client.keyboard.setClipboard(activityFinder.activityv4PointReport());
                ExplorationNotifier.info(this.getName(), "Finder report copied.");
            }));
            this.sections.put("Copy Finder Report", "Status");
            this.add(new ActionSetting("Clear Location Evidence", "Clear received positions, activity, inferred areas and survey history for this session.", () -> "Clear evidence", () -> {
                activityFinder.activityv4ClearLocationEvidence();
                ExplorationNotifier.info(this.getName(), "Location evidence cleared.");
            }));
            this.sections.put("Clear Location Evidence", "Status");
            this.add(new ActionSetting("Start Mob Survey", "Collect nearby mobs at the nearest possible area, or your current position. Repeat here to keep check history.", () -> "Start / repeat", () -> ExplorationNotifier.info(this.getName(), activityFinder.activityv4StartMobSurvey())));
            this.sections.put("Start Mob Survey", "Mob return survey");
            this.add(new ActionSetting("Stop Mob Survey", "Stop the guide and clear its session-only comparison history.", () -> "Stop / clear", activityFinder::activityv4StopMobSurvey));
            this.sections.put("Stop Mob Survey", "Mob return survey");
            this.add(new ActionSetting("Finder Status", "Show the current evidence counts and the last reason Auto RTP stopped.", () -> "Show status", () -> ExplorationNotifier.info(this.getName(), activityFinder.activityv4FinderStatus())));
            this.sections.put("Finder Status", "Status");
            this.add(new ActionSetting("Copy Search Coordinates", "Copy all sustained mob attention regions, their search radii and unknown-height labels.", () -> "Copy search areas", () -> {
                this.client.keyboard.setClipboard(activityFinder.activityv4SearchCoordinates());
                ExplorationNotifier.info(this.getName(), "Mob search details copied.");
            }));
            this.sections.put("Copy Search Coordinates", "Mob attention");
            this.add(new ActionSetting("Save Mob Recording", "Save the bounded local mob packet recording. It contains received observations, not full server NBT.", () -> "Save recording", () -> ExplorationNotifier.info(this.getName(), activityFinder.activityv4SaveMobRecording())));
            this.sections.put("Save Mob Recording", "Mob attention");
            this.add(new ActionSetting("Save Mob Search Areas", "Save current mob attention regions as waypoints with unknown Y and their uncertainty details.", () -> "Save search areas", () -> {
                List<MobHeadBearingTracker.MobAttentionCandidate> candidates = activityFinder.activityv4MobCandidates();
                if (candidates.isEmpty()) {
                    ExplorationNotifier.info(this.getName(), "No sustained mob attention regions to save.");
                    return;
                }
                WaypointSession waypointManager = ExplorationInit.waypoints();
                WaypointStore waypointStore = waypointManager.store();
                if (waypointStore == null) {
                    ExplorationNotifier.warn(this.getName(), waypointManager.status());
                    return;
                }
                ArrayList<WaypointStore.WaypointEvidence> searchWaypoints = new ArrayList<WaypointStore.WaypointEvidence>();
                for (MobHeadBearingTracker.MobAttentionCandidate candidate : candidates) {
                    long newestPacketTime = candidate.newestAt();
                    int mobCount = candidate.mobs();
                    long searchRadius = Math.round(candidate.radius());
                    searchWaypoints.add(new WaypointStore.WaypointEvidence("Mob attention area", waypointManager.dimension(), (int)Math.floor(candidate.x()), null, (int)Math.floor(candidate.z()), "Activity V4 \u00b7 mob attention", "Experimental search radius ~" + searchRadius + " blocks; " + mobCount + " mobs; player and base unconfirmed; packet time " + newestPacketTime));
                }
                try {
                    int addedCount;
                    int savedCount = addedCount = waypointStore.addEvidenceBatch(searchWaypoints, false).size();
                    ExplorationNotifier.info(this.getName(), "Saved " + savedCount + " search areas with unknown Y.");
                }
                catch (IOException saveError) {
                    String errorMessage = saveError.getMessage();
                    ExplorationNotifier.warn(this.getName(), "Could not save search areas: " + errorMessage);
                }
            }));
            this.sections.put("Save Mob Search Areas", "Mob attention");
        }
    }

    private static String humanizeName(String rawName) {
        String capitalizedName;
        String spacedName = rawName.replace('-', ' ').replace('_', ' ').trim();
        if (spacedName.isEmpty()) {
            capitalizedName = spacedName;
        } else {
            String remainder = spacedName.substring(1);
            char firstLetter = Character.toUpperCase(spacedName.charAt(0));
            capitalizedName = firstLetter + remainder;
        }
        return capitalizedName;
    }

    ConfigOption<?, ?> originalSetting(String settingName) {
        return this.sourceSettings.get(settingName);
    }

    public String section(String settingName) {
        return this.sections.getOrDefault(settingName, "");
    }

    @Override
    public String getWarning() {
        String moduleWarning = this.extensionModule.warningMessage();
        return moduleWarning == null ? super.getWarning() : moduleWarning;
    }

    private static String displayNameForModuleId(String moduleId) {
        return switch (moduleId) {
            case "activity-v4", "activity-v4-legacy" -> "Activity V4";
            case "auto-ore-miner", "auto-mine" -> "Ore Miner Plus";
            case "tunnel-base-finder", "tunnel-finder" -> "Tunnel Finder";
            case "schematic-builder", "auto-build" -> "Advanced Builder";
            case "auction-buyer", "auto-ah" -> "Auction Buyer";
            case "build-leftovers" -> "Build Leftovers";
            default -> Arrays.stream(moduleId.split("-")).map(word -> {
                String capitalizedWord;
                if (word.isEmpty()) {
                    capitalizedWord = word;
                } else {
                    String wordRemainder = word.substring(1);
                    char wordInitial = Character.toUpperCase(word.charAt(0));
                    capitalizedWord = wordInitial + wordRemainder;
                }
                return capitalizedWord;
            }).reduce((joinedWords, nextWord) -> {
                String appendedWord = nextWord;
                String precedingWords = joinedWords;
                return precedingWords + " " + appendedWord;
            }).orElse(moduleId);
        };
    }

    @Override
    public boolean showInGui() {
        return true;
    }

    public FeatureModule source() {
        return this.extensionModule;
    }

    public List<ExtensionWidgets.CustomWidget> widgets() {
        return List.copyOf(this.customWidgets);
    }

    private <T> void bind(Setting<T> guiSetting, ConfigOption<?, ?> sourceSetting, Supplier<T> sourceReader, Consumer<T> sourceWriter) {
        guiSetting.visibleWhen(sourceSetting::isVisible);
        this.add(guiSetting);
        this.sections.put(guiSetting.getName(), this.section);
        this.sourceSettings.put(guiSetting.getName(), sourceSetting);
        Object[] lastSynced = new Object[]{guiSetting.get()};
        this.syncActions.add(() -> {
            T guiValue = guiSetting.get();
            T sourceValue = sourceReader.get();
            if (!Objects.equals(guiValue, lastSynced[0])) {
                sourceWriter.accept(guiValue);
                lastSynced[0] = sourceReader.get();
                if (!Objects.equals(guiValue, lastSynced[0])) {
                    guiSetting.set(sourceReader.get());
                }
            } else if (!Objects.equals(sourceValue, lastSynced[0])) {
                guiSetting.set(sourceValue);
                lastSynced[0] = sourceValue;
            }
        });
    }

    private NumberSetting number(String settingName, String description, double initialValue, double minimum, double maximum, double step, ConfigOption<?, ?> sourceSetting, Supplier<Double> sourceReader, Consumer<Double> sourceWriter) {
        if (minimum == 0.0 && maximum == 0.0) {
            minimum = -1.0E9;
            maximum = 1.0E9;
        }
        NumberSetting numberSetting = new NumberSetting(settingName, description, initialValue, minimum, maximum, step);
        this.bind(numberSetting, sourceSetting, sourceReader, sourceWriter);
        return numberSetting;
    }

    private void adapt(String displayName, ConfigOption<?, ?> sourceSetting) {
        String description = sourceSetting.description;
        if (sourceSetting instanceof ToggleOption) {
            ToggleOption booleanSetting = (ToggleOption)sourceSetting;
            this.bind(new BooleanSetting(displayName, description, booleanSetting.isOn()), sourceSetting, booleanSetting::isOn, booleanSetting::set);
        } else if (sourceSetting instanceof IntegerOption) {
            IntegerOption intSetting = (IntegerOption)sourceSetting;
            this.number(displayName, description, intSetting.intValue(), intSetting.minimum, intSetting.maximum, 1.0, sourceSetting, () -> (double)intSetting.intValue(), newNumber -> intSetting.set(newNumber.intValue()));
        } else if (sourceSetting instanceof DecimalOption) {
            DecimalOption decimalSetting = (DecimalOption)sourceSetting;
            this.number(displayName, description, decimalSetting.doubleValue(), decimalSetting.minimum, decimalSetting.maximum, Math.pow(10.0, -decimalSetting.getDecimalPlaces()), sourceSetting, decimalSetting::doubleValue, decimalSetting::set);
        } else if (sourceSetting instanceof ChoiceOption) {
            ChoiceOption enumSetting = (ChoiceOption)sourceSetting;
            String[] modeNames = Arrays.stream(enumSetting.getChoices()).map(Enum::name).toArray(String[]::new);
            this.bind(new ModeSetting(displayName, description, ((Enum)enumSetting.get()).name(), modeNames), sourceSetting, () -> ((Enum)enumSetting.get()).name(), modeName -> enumSetting.applyJson((JsonElement)new JsonPrimitive(modeName)));
        } else if (sourceSetting instanceof ColorOption) {
            ColorOption colorSetting = (ColorOption)sourceSetting;
            NumberSetting[] channelSettings = new NumberSetting[4];
            for (int channelIndex = 0; channelIndex < 4; ++channelIndex) {
                int bitShift = channelIndex * 8;
                String channelName = (new String[]{"blue", "green", "red", "alpha"})[channelIndex];
                String colorName = displayName;
                channelSettings[channelIndex] = this.number(colorName + " " + channelName, description, colorSetting.argb() >>> bitShift & 0xFF, 0.0, 255.0, 1.0, sourceSetting, () -> (double)(colorSetting.argb() >>> bitShift & 0xFF), channelValue -> colorSetting.set(colorSetting.argb() & ~(255 << bitShift) | (channelValue.intValue() & 0xFF) << bitShift));
            }
            this.customWidgets.addAll(ExtensionWidgets.color(displayName, channelSettings, sourceSetting::isVisible));
            this.sections.put(displayName, this.section);
            String opacityBaseName = displayName;
            this.sections.put(opacityBaseName + " opacity", this.section);
        } else if (sourceSetting instanceof TextOption) {
            TextOption textSetting = (TextOption)sourceSetting;
            this.bind(new LimitedTextSetting(displayName, description, textSetting.get(), textSetting.getMaxLength()), sourceSetting, textSetting::get, textSetting::set);
        } else if (sourceSetting instanceof ListOption) {
            ListOption listSetting = (ListOption)sourceSetting;
            boolean semicolonSeparated = sourceSetting instanceof StringListOption;
            Supplier<String> listReader = () -> {
                ArrayList<String> entryTexts = new ArrayList<String>();
                for (JsonElement element : listSetting.toJson().getAsJsonArray()) {
                    entryTexts.add(element.getAsString());
                }
                return String.join((CharSequence)(semicolonSeparated ? "; " : ", "), entryTexts);
            };
            String separatorHint = semicolonSeparated ? " Separate entries with semicolons. Commas within an entry stay together." : " Separate entries with commas; item names use minecraft:item_name.";
            String baseDescription = description;
            this.bind(new LimitedTextSetting(displayName, baseDescription + separatorHint, listReader.get(), 65536), sourceSetting, listReader, listText -> {
                JsonArray entryArray = new JsonArray();
                for (String listEntry : listText.split(semicolonSeparated ? "[;\\r\\n]+" : "[,\\r\\n]+")) {
                    if (listEntry.isBlank()) continue;
                    entryArray.add(listEntry.trim());
                }
                listSetting.applyJson((JsonElement)entryArray);
            });
        } else {
            String settingClassName = sourceSetting.getClass().getName();
            throw new IllegalArgumentException("Unsupported extension setting: " + settingClassName);
        }
    }

    public void sync() {
        if (this.changing) {
            return;
        }
        for (Runnable syncAction : this.syncActions) {
            syncAction.run();
        }
        if (this.isEnabled() && !this.extensionModule.isEnabled()) {
            this.setEnabled(false);
        }
    }

    @Override
    public List<Setting<?>> getSettings() {
        this.sync();
        return super.getSettings();
    }

    @Override
    protected void onEnable() {
        this.changing = true;
        try {
            for (Runnable syncAction : this.syncActions) {
                syncAction.run();
            }
            if (PlayerControlArbiter.controlsPlayer(this.extensionModule)) {
                PlayerControlArbiter.claimControls(this);
            }
            this.extensionModule.setEnabled(true);
        }
        finally {
            this.changing = false;
        }
        if (!this.extensionModule.isEnabled()) {
            this.setEnabled(false);
        }
    }

    @Override
    protected void onDisable() {
        this.extensionModule.setEnabled(false);
    }

    @Override
    public void disconnected() {
        this.setEnabled(false);
    }

    private static final class LimitedTextSetting
    extends TextSetting {
        private final int limit;

        LimitedTextSetting(String settingName, String description, String initialValue, int maxLength) {
            super(settingName, description, initialValue);
            this.limit = maxLength;
        }

        @Override
        public void set(String newText) {
            if (newText == null) {
                newText = "";
            }
            this.value = newText.substring(0, Math.min(newText.length(), this.limit));
        }
    }
}
