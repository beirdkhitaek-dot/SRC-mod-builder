package dev.ferroe.module;

import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.module.modules.client.DiscordPresenceModule;
import dev.ferroe.module.modules.client.HudModule;
import dev.ferroe.module.modules.client.SpotifyHudModule;
import dev.ferroe.module.modules.combat.AimAssistModule;
import dev.ferroe.module.modules.combat.AnchorMacroModule;
import dev.ferroe.module.modules.combat.AutoCrystalModule;
import dev.ferroe.module.modules.combat.AutoInventoryTotemModule;
import dev.ferroe.module.modules.combat.AutoTotemModule;
import dev.ferroe.module.modules.combat.CrystalOptimizerModule;
import dev.ferroe.module.modules.combat.StaticHitBoxesModule;
import dev.ferroe.module.modules.combat.DoubleAnchorModule;
import dev.ferroe.module.modules.combat.ElytraSwapModule;
import dev.ferroe.module.modules.combat.HoverTotemModule;
import dev.ferroe.module.modules.combat.MaceSwapModule;
import dev.ferroe.module.modules.combat.ShieldBreakerModule;
import dev.ferroe.module.modules.combat.TriggerbotModule;
import dev.ferroe.module.modules.misc.AutoToolModule;
import dev.ferroe.module.modules.donut.AutoSpawnerSellModule;
import dev.ferroe.module.modules.donut.ChunkFinderModule;
import dev.ferroe.module.modules.donut.SusChunkFinderModule;
import dev.ferroe.module.modules.misc.AutoTpaModule;
import dev.ferroe.module.modules.donut.FakePayModule;
import dev.ferroe.module.modules.donut.FakeStatsModule;
import dev.ferroe.module.modules.donut.NetheriteFinderModule;
import dev.ferroe.module.modules.donut.RegionMapModule;
import dev.ferroe.module.modules.donut.RtpBaseFinderModule;
import dev.ferroe.module.modules.donut.SpawnerProtectModule;
import dev.ferroe.module.modules.donut.StaffListModule;
import dev.ferroe.module.modules.donut.TunnelBaseFinderModule;
import dev.ferroe.module.modules.misc.AutoClickerModule;
import dev.ferroe.module.modules.misc.AutoMineModule;
import dev.ferroe.module.modules.misc.AutoWalkModule;
import dev.ferroe.module.modules.misc.CoordSnapperModule;
import dev.ferroe.module.modules.misc.FastUseModule;
import dev.ferroe.module.modules.render.FreeLookModule;
import dev.ferroe.module.modules.misc.FreecamModule;
import dev.ferroe.module.modules.misc.NameProtectModule;
import dev.ferroe.module.modules.misc.SkinProtectModule;
import dev.ferroe.module.modules.misc.SprintModule;
import dev.ferroe.module.modules.misc.WeatherNotifierModule;
import dev.ferroe.module.modules.misc.ZoomModule;
import dev.ferroe.util.ModuleKeybindGuard;
import net.minecraft.client.Minecraft;
import dev.ferroe.module.modules.render.BlockEspModule;
import dev.ferroe.module.modules.render.FullbrightModule;
import dev.ferroe.module.modules.render.HoleEspModule;
import dev.ferroe.module.modules.render.JumpCirclesModule;
import dev.ferroe.module.modules.render.MobEspModule;
import dev.ferroe.module.modules.render.NameTagsModule;
import dev.ferroe.module.modules.render.PlayerEspModule;
import dev.ferroe.module.modules.render.StorageEspModule;
import dev.ferroe.module.modules.render.SwingSpeedModule;
import dev.ferroe.module.modules.render.TargetHudModule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();
    private final Map<Category, List<Module>> byCategory = new LinkedHashMap<>();

    public final ClickGuiModule clickGui;
    public final HudModule hud;
    public final SpotifyHudModule spotifyHud;
    public final DiscordPresenceModule discordPresence;
    public final TargetHudModule targetHud;

    public AimAssistModule aimAssist;
    public AnchorMacroModule anchorMacro;
    public AutoCrystalModule autoCrystal;
    public AutoTotemModule autoTotem;
    public AutoInventoryTotemModule autoInventoryTotem;
    public CrystalOptimizerModule crystalOptimizer;
    public DoubleAnchorModule doubleAnchor;
    public ElytraSwapModule elytraSwap;
    public StaticHitBoxesModule staticHitBoxes;
    public HoverTotemModule hoverTotem;
    public MaceSwapModule maceSwap;
    public ShieldBreakerModule shieldBreaker;
    public TriggerbotModule triggerbot;

    public SprintModule sprint;
    public AutoWalkModule autoWalk;
    public AutoMineModule autoMine;
    public NameProtectModule nameProtect;
    public NameTagsModule nameTags;
    public FreecamModule freecam;
    public ZoomModule zoom;
    public SkinProtectModule skinProtect;
    public AutoClickerModule autoClicker;
    public FastUseModule fastUse;
    public CoordSnapperModule coordSnapper;
    public WeatherNotifierModule weatherNotifier;
    public FreeLookModule freeLook;

    public SpawnerProtectModule spawnerProtect;
    public FakeStatsModule fakeStats;
    public FakePayModule fakePay;
    public RegionMapModule regionMap;
    public AutoTpaModule autoTpa;
    public NetheriteFinderModule netheriteFinder;
    public AutoToolModule autoTool;
    public AutoSpawnerSellModule autoSpawnerSell;
    public RtpBaseFinderModule rtpBaseFinder;
    public TunnelBaseFinderModule tunnelBaseFinder;
    public StaffListModule staffList;
    public SusChunkFinderModule susChunkFinder;
    public ChunkFinderModule chunkFinder;
    public dev.ferroe.module.modules.addon.TunnelerModule tunneler;
    public dev.ferroe.module.modules.chuklvisual.GoobaSusChunkModule goobaSusChunk;
    public dev.ferroe.module.modules.chuklvisual.SusChunkV2Module susChunkV2;
    public dev.ferroe.module.modules.chuklvisual.ChunkFinderV1Module chunkFinderV1;
    public dev.ferroe.module.modules.chuklvisual.AmethystEspModule amethystEsp;

    public FullbrightModule fullbright;
    public HoleEspModule holeEsp;
    public PlayerEspModule playerEsp;
    public StorageEspModule storageEsp;
    public BlockEspModule blockEsp;
    public MobEspModule mobEsp;
    public SwingSpeedModule swingSpeed;
    public JumpCirclesModule jumpCircles;

    private Runnable openGuiAction = () -> {};
    private BiConsumer<Module, Boolean> toggleListener = (m, e) -> {};

    public ModuleManager() {
        for (Category category : Category.values()) {
            byCategory.put(category, new ArrayList<>());
        }

        register(clickGui = new ClickGuiModule());
        register(hud = new HudModule());
        register(spotifyHud = new SpotifyHudModule());
        register(discordPresence = new DiscordPresenceModule());

        register(aimAssist = new AimAssistModule());
        register(anchorMacro = new AnchorMacroModule());
        register(autoCrystal = new AutoCrystalModule());
        register(autoTotem = new AutoTotemModule());
        register(autoInventoryTotem = new AutoInventoryTotemModule());
        register(crystalOptimizer = new CrystalOptimizerModule());
        register(doubleAnchor = new DoubleAnchorModule());
        register(elytraSwap = new ElytraSwapModule());
        register(staticHitBoxes = new StaticHitBoxesModule());
        register(hoverTotem = new HoverTotemModule());
        register(maceSwap = new MaceSwapModule());
        register(shieldBreaker = new ShieldBreakerModule());
        register(triggerbot = new TriggerbotModule());

        register(sprint = new SprintModule());
        register(autoWalk = new AutoWalkModule());
        register(autoMine = new AutoMineModule());
        register(nameProtect = new NameProtectModule());
        register(freecam = new FreecamModule());
        register(zoom = new ZoomModule());
        register(skinProtect = new SkinProtectModule());
        register(autoClicker = new AutoClickerModule());
        register(fastUse = new FastUseModule());
        register(coordSnapper = new CoordSnapperModule());
        register(weatherNotifier = new WeatherNotifierModule());
        register(autoTool = new AutoToolModule());

        register(spawnerProtect = new SpawnerProtectModule());
        register(fakeStats = new FakeStatsModule());
        register(fakePay = new FakePayModule());
        register(regionMap = new RegionMapModule());
        register(autoTpa = new AutoTpaModule());
        register(netheriteFinder = new NetheriteFinderModule());
        register(autoSpawnerSell = new AutoSpawnerSellModule());
        register(rtpBaseFinder = new RtpBaseFinderModule());
        register(tunnelBaseFinder = new TunnelBaseFinderModule());
        register(staffList = new StaffListModule());
        register(susChunkFinder = new SusChunkFinderModule());
        register(chunkFinder = new ChunkFinderModule());

        register(tunneler = new dev.ferroe.module.modules.addon.TunnelerModule());
        register(goobaSusChunk = new dev.ferroe.module.modules.chuklvisual.GoobaSusChunkModule());
        register(susChunkV2 = new dev.ferroe.module.modules.chuklvisual.SusChunkV2Module());
        register(chunkFinderV1 = new dev.ferroe.module.modules.chuklvisual.ChunkFinderV1Module());
        register(amethystEsp = new dev.ferroe.module.modules.chuklvisual.AmethystEspModule());

        register(fullbright = new FullbrightModule());
        register(holeEsp = new HoleEspModule());
        register(freeLook = new FreeLookModule());
        register(swingSpeed = new SwingSpeedModule());
        register(playerEsp = new PlayerEspModule());
        register(storageEsp = new StorageEspModule());
        register(blockEsp = new BlockEspModule());
        register(mobEsp = new MobEspModule());
        register(jumpCircles = new JumpCirclesModule());
        register(nameTags = new NameTagsModule());
        register(targetHud = new TargetHudModule());
    }

    public void register(Module module) {
        modules.add(module);
        byCategory.get(module.getCategory()).add(module);
        module.setToggleCallback(this::notifyToggle);
    }

    public List<Module> all() { return modules; }
    public List<Module> inCategory(Category category) { return byCategory.get(category); }

    public void setOpenGuiAction(Runnable action) { this.openGuiAction = action; }
    public void setToggleListener(BiConsumer<Module, Boolean> listener) { this.toggleListener = listener; }

    public void notifyToggle(Module module, boolean enabled) {
        toggleListener.accept(module, enabled);
    }

    public boolean onKeyPressed(int keyCode) {
        if (!ModuleKeybindGuard.inGame(Minecraft.getInstance())) {
            return false;
        }
        if (clickGui.getKeybind().matches(keyCode)) {
            clickGui.toggle();
            return true;
        }
        boolean handled = false;
        for (Module module : modules) {
            if (module != clickGui && module.getKeybind().matches(keyCode)) {
                if (module == zoom && zoom.isHoldMode()) {
                    continue;
                }
                module.toggle();
                handled = true;
            }
        }
        for (Module module : modules) {
            if (module.isEnabled() && module.onKeyPress(keyCode)) {
                handled = true;
            }
        }
        return handled;
    }

    public void onTick() {
        if (zoom != null && zoom.isHoldMode()) {
            zoom.syncHoldEnableState();
        }
        for (Module module : modules) {
            if (module.isEnabled() && module.getCategory() != Category.COMBAT) {
                module.onTick();
            }
        }
    }

    public void onCombatTick() {
        for (Module module : modules) {
            if (module.isEnabled() && module.getCategory() == Category.COMBAT) {
                module.onTick();
            }
        }
    }
}
