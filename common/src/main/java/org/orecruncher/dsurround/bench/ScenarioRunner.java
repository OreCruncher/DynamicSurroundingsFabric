// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.bench;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.platform.Platform;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.commands.handlers.SeasonCommandHandler;
import org.orecruncher.dsurround.commands.handlers.WeatherCommandHandler;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.config.ConfigPreset;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.platform.DevExit;
import org.orecruncher.dsurround.profiling.ProfileScene;
import org.orecruncher.dsurround.profiling.Profiler;
import org.orecruncher.dsurround.runtime.audio.EnhancedSoundProcessor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

/**
 * Runs a {@link Scenario} in a development client, then closes the game: opens (or makes) its world, and for each run
 * applies its settings, goes to its scene (found by biome, or remembered in the world), runs the scene's commands,
 * waits for the terrain to be drawn and a warm-up, takes a screenshot and records a profile (/dsprofile). Everything
 * goes in {@code bench-results/<scenario>-<time>/} in the game's folder, with a {@code manifest.json} saying what each
 * run was, and {@code bench-results/latest.txt} names that folder. Stops at the first failure, writing the manifest
 * with it, and closes the game whatever happens.
 * <p>
 * Driven by the client tick, one step at a time; nothing here blocks the game. Commands are run as the player would
 * type them: the built-in server's (time, weather, gamerule) on the server with its full permission, so the world
 * needn't allow cheats; the mod's own (/dsweather) on the client.
 */
public final class ScenarioRunner {

    // The session's master and music volumes where the scenario gives none: low, for whoever wears the headset. The
    // volume changes nothing measured as long as it isn't 0 (a sound that works out to 0 isn't played, nor processed)
    private static final double QUIET_MASTER = 0.10D;
    private static final double QUIET_MUSIC = 0.01D;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    // How long each wait may take before the run is given up
    // A modpack of a hundred mods or more can take minutes to load
    private static final int OPEN_SECONDS = 600;
    private static final int FIND_SECONDS = 300;
    private static final int ARRIVE_SECONDS = 60;
    // How far above or below the scene's place the player may be and have arrived, in blocks
    private static final double ARRIVE_DRIFT = 6D;
    private static final int DRAWN_SECONDS = 90;
    // At least this long after arriving before the terrain is taken as drawn: it starts out with nothing to draw
    private static final int SETTLE_SECONDS = 3;
    private static final int TICKS_PER_SECOND = 20;
    private static final String SETTINGS_TO_RESTORE = "settings-to-restore.json";
    // How long a screen other than the title screen stays up before the world is opened over it: a modpack's own (a
    // mod's first-run notice, a title screen of its own)
    private static final int OTHER_SCREEN_SECONDS = 5;
    // How long the game may take to exit once a run is over, before it is ended
    private static final int SHUTDOWN_GRACE_SECONDS = 60;
    // How far around the player a scene's commands may build or summon (the crowd reaches 40 blocks out)
    private static final int SCENE_REACH = 40;
    private static final BlockPos FIND_FROM = new BlockPos(0, 64, 0);

    private final Scenario scenario;
    private final Path results;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final JsonObject manifest = new JsonObject();
    // Mods that draw in the game's place, named in the manifest (renderingMods)
    @Lifetime(Lifetime.Scope.GAME)
    private static final List<String> RENDERING_MODS = List.of("sodium", "iris", "oculus");
    private final JsonArray runResults = new JsonArray();
    private final Map<String, SceneLocations.Location> sessionScenes = new HashMap<>();
    // What a command says when it fails only because there was nothing to change: a scene's building commands, once
    // the scene is built, and a setup's gamerule or time already at its value (26.3 calls that a failure)
    static final Set<String> NOTHING_TO_CHANGE = Set.of("commands.fill.failed", "commands.setblock.failed",
            "commands.clone.failed", "argument.entity.notfound.entity", "commands.gamerule.not_set",
            "commands.time.set.already_at_time", "commands.time.set.already_at_time_marker");
    // The boats kept going in this scene, how fast and around where
    private double boatSpeed;
    // How fast the player is flown east in this scene, and how high: over the mountains and trees
    private static final double FLY_HEIGHT = 230D;
    private double flySpeed;
    private Vec3 boatMiddle = Vec3.ZERO;
    // The window size the bench set last (0 until it sets one)
    private int windowWidth;
    private int windowHeight;
    // The render distance the session started with, put back at its end (0 until read)
    private int sessionRenderDistance;
    // Server commands that failed, from the server's thread
    private final Set<String> commandFailures = ConcurrentHashMap.newKeySet();
    private final JsonArray failedCommands = new JsonArray();
    private @Nullable Step current;
    private int stepTicks;
    // The screen up while the world waits to be opened, if not the title screen, and for how many ticks
    private @Nullable Screen waitingScreen;
    private int waitingScreenTicks;
    private boolean finished;
    private @Nullable SceneLocations locations;
    private @Nullable ConfigPreset baseline;
    // The scene's sounds while a run warms up and records
    private @Nullable BenchSounds sounds;
    // The leak check, if the scenario asks for one: following every level from the start
    private final @Nullable LeakCheck leaks;

    private ScenarioRunner(Scenario scenario, Path results) {
        this.scenario = scenario;
        this.results = results;
        this.leaks = scenario.leakCheck() != null ? new LeakCheck() : null;
    }

    /**
     * One thing to do, ticked until it is done
     *
     * @param tick     does it, or checks; true once done
     * @param timeout  ticks it may take, 0 for one go
     */
    private record Step(String name, BooleanSupplier tick, int timeout) {
    }

    static void start(Path file) {
        // NeoForge sets the mod up while mods are constructed, before the game's client exists: the scenario is read
        // on the client's first tick
        var state = new Object() {
            boolean begun;
            @Nullable ScenarioRunner runner;
        };
        ClientTickEvent.CLIENT_POST.register(mc -> {
            if (!state.begun) {
                state.begun = true;
                state.runner = create(mc, file);
            }
            if (state.runner != null)
                state.runner.tick();
        });
    }

    private static @Nullable ScenarioRunner create(Minecraft mc, Path file) {
        var resultsRoot = mc.gameDirectory.toPath().resolve("bench-results");
        Scenario scenario;
        try {
            scenario = Scenario.read(file);
        } catch (Exception e) {
            Library.LOGGER.error(e, "Bench: unable to read the scenario %s", file);
            writeFailure(resultsRoot, file, e);
            mc.execute(mc::stop);
            return null;
        }
        var results = resultsRoot.resolve(scenario.name() + "-" + LocalDateTime.now().format(STAMP));
        var runner = new ScenarioRunner(scenario, results);
        runner.begin(file);
        return runner;
    }

    private void begin(Path file) {
        try {
            Files.createDirectories(this.results);
            Files.writeString(this.results.getParent().resolve("latest.txt"), this.results.toAbsolutePath().toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Library.LOGGER.error(e, "Bench: unable to make the results folder %s", this.results);
        }
        this.manifest.addProperty("scenario", file.toAbsolutePath().toString());
        this.manifest.addProperty("started", LocalDateTime.now().toString());
        this.manifest.addProperty("world", this.scenario.world());
        this.manifest.add("renderingMods", renderingMods());
        this.manifest.add("runs", this.runResults);
        this.manifest.add("failedCommands", this.failedCommands);
        this.manifest.addProperty("finished", false);
        Library.LOGGER.info("Bench: running %s, results in %s", file, this.results);

        this.step("open the world", this::openWorld, 0);
        this.step("wait for the world", () -> {
            var mc = Minecraft.getInstance();
            return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.gui.screen() == null;
        }, OPEN_SECONDS * TICKS_PER_SECOND);
        this.step("set up the session", this::setUpSession, 0);
    }

    private void step(String name, BooleanSupplier tick, int timeout) {
        this.steps.add(new Step(name, tick, timeout));
    }

    private void tick() {
        if (this.finished)
            return;
        try {
            if (this.sounds != null)
                this.sounds.tick();
            if (this.leaks != null)
                this.leaks.follow(Minecraft.getInstance().level);
            if (this.boatSpeed > 0D)
                BenchBoats.tick(server(), this.boatMiddle, this.boatSpeed);
            var flying = Minecraft.getInstance().player;
            if (this.flySpeed > 0D && flying != null) {
                flying.getAbilities().flying = true;
                // At a height held, or it sinks to where it sat waiting for the warm-up, and into the mountains
                flying.setDeltaMovement(Vec3.ZERO);
                flying.setPos(flying.getX() + this.flySpeed, FLY_HEIGHT, flying.getZ());
            }
            if (this.current == null) {
                this.current = this.steps.poll();
                this.stepTicks = 0;
                if (this.current == null) {
                    this.finish(null);
                    return;
                }
                Library.LOGGER.info("Bench: %s", this.current.name());
            }
            this.stepTicks++;
            if (this.current.tick().getAsBoolean()) {
                this.current = null;
            } else if (this.current.timeout() > 0 && this.stepTicks > this.current.timeout()) {
                throw new IllegalStateException("timed out: " + this.current.name());
            }
        } catch (Exception e) {
            Library.LOGGER.error(e, "Bench: failed at %s", this.current == null ? "?" : this.current.name());
            this.finish(e);
        }
    }

    /**
     * Opens the scenario's world from the title screen, making it first if it isn't there; false until the title screen
     * shows (or the first launch's accessibility screen), or another screen has stayed up {@link #OTHER_SCREEN_SECONDS}
     */
    private boolean openWorld() {
        var mc = Minecraft.getInstance();
        // The first launch's accessibility screen, and pausing when the window loses focus, would hold a run up; and
        // with no keyboard or mouse input since launch, the AFK frame limit holds the game to 10 fps from the start
        mc.options.onboardAccessibility = false;
        mc.options.pauseOnLostFocus = false;
        mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        if (mc.gui.overlay() != null || mc.level != null || mc.gui.screen() == null)
            return false;
        var screen = mc.gui.screen();
        if (!(screen instanceof TitleScreen) && !screen.getClass().getSimpleName().contains("Onboarding")) {
            if (screen != this.waitingScreen) {
                this.waitingScreen = screen;
                this.waitingScreenTicks = 0;
            }
            if (++this.waitingScreenTicks < OTHER_SCREEN_SECONDS * TICKS_PER_SECOND)
                return false;
            Library.LOGGER.info("Bench: opening the world over %s", screen.getClass().getName());
            this.manifest.addProperty("openedOver", screen.getClass().getName());
        }
        mc.options.save();

        var name = this.scenario.world();
        if (mc.getLevelSource().levelExists(name)) {
            mc.createWorldOpenFlows().openWorld(name, () -> this.finish(new IllegalStateException("opening the world was cancelled")));
        } else {
            Library.LOGGER.info("Bench: making the world %s", name);
            var settings = new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
            var options = this.scenario.seed().isPresent()
                    ? new WorldOptions(this.scenario.seed().getAsLong(), true, false)
                    : WorldOptions.defaultWithRandomSeed();
            mc.createWorldOpenFlows().createFreshLevel(name, settings, options, WorldPresets::createNormalWorldDimensions, new TitleScreen());
        }
        return true;
    }

    private boolean setUpSession() {
        var mc = Minecraft.getInstance();
        var server = server();
        this.manifest.addProperty("seed", server.getWorldGenSettings().options().seed());
        try {
            this.locations = SceneLocations.load(server.getWorldPath(LevelResource.ROOT));
        } catch (IOException e) {
            throw new IllegalStateException("unable to read the world's scenes", e);
        }
        try {
            this.locations.noteModsIfUnknown(server.getWorldGenSettings().options().seed());
        } catch (IOException e) {
            Library.LOGGER.warn("Bench: unable to note the mods with the scenes: %s", e);
        }
        // The mods that differ from those the remembered scenes were found with: worldgen mods move biomes
        var modChanges = new JsonArray();
        this.locations.modChanges().forEach(modChanges::add);
        this.manifest.add("modChangesSinceScenes", modChanges);

        if (this.scenario.vsync() != null)
            mc.options.enableVsync().set(this.scenario.vsync());
        if (this.scenario.improvedTransparency() != null)
            mc.options.improvedTransparency().set(this.scenario.improvedTransparency());
        this.scenario.maxFps().ifPresent(fps -> mc.options.framerateLimit().set(fps));
        mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(this.scenario.volume().orElse(QUIET_MASTER));
        var musicVolume = this.scenario.musicVolume().orElse(QUIET_MUSIC);
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(musicVolume);
        // What was already playing stops too
        if (musicVolume <= 0)
            mc.getMusicManager().stopPlaying();
        if (this.scenario.width().isPresent() && this.scenario.height().isPresent())
            this.setWindow(this.scenario.width().getAsInt(), this.scenario.height().getAsInt());
        this.sessionRenderDistance = mc.options.renderDistance().get();
        // Its hints would sit in every screenshot
        mc.getTutorial().setStep(TutorialSteps.NONE);
        mc.options.save();
        for (var command : this.scenario.setup())
            this.command(command);

        // Every run's settings, checked before anything is recorded, and as they all are now, to put back before each
        var config = ContainerManager.resolve(Configuration.class);
        var all = new LinkedHashMap<String, JsonElement>();
        var problems = new ArrayList<String>();
        for (var run : this.scenario.runs()) {
            all.putAll(run.settings());
            new ConfigPreset(run.label(), null, null, false, run.settings()).validated(config, p -> true, problems::add);
        }
        if (!problems.isEmpty())
            throw new IllegalArgumentException("settings that can't be applied: " + String.join("; ", problems));
        this.recoverSettings(config);
        this.baseline = new ConfigPreset("baseline", null, null, false, all).current(config);
        this.keepBaseline();

        var order = this.scenario.order();
        for (int i = 0; i < order.size(); i++)
            this.queueRun(i, order.get(i));
        if (this.leaks != null && this.scenario.leakCheck() != null)
            this.queueLeakCheck(this.leaks, this.scenario.leakCheck());
        return true;
    }

    // How long the garbage is collected for before a leak check looks, and the longest the server may take to stop
    private static final int COLLECT_SECONDS = 5;
    private static final int SERVER_STOP_SECONDS = 120;

    /**
     * The leak check, after the runs: to each of its dimensions and back to the overworld, so many times, staying a
     * while in each; then every client level but the player's should be collectable. Then out to the title screen,
     * after which every level should be. See {@link LeakCheck}
     */
    private void queueLeakCheck(LeakCheck leaks, Scenario.LeakCheckSpec spec) {
        var home = new double[3];
        this.step("leak check: start", () -> {
            this.flySpeed = 0D;
            this.boatSpeed = 0D;
            this.stopSounds();
            var player = Minecraft.getInstance().player;
            home[0] = player.getX();
            home[1] = player.getY();
            home[2] = player.getZ();
            leaks.followServer(server());
            leaks.noteSizes("start");
            return true;
        }, 0);
        for (int cycle = 1; cycle <= spec.cycles(); cycle++) {
            for (var dimension : spec.dimensions()) {
                this.travel("leak check %d: to %s".formatted(cycle, dimension), leaks, dimension,
                        () -> new double[]{0.5D, 100D, 0.5D}, spec.stay());
                this.travel("leak check %d: back to the overworld".formatted(cycle), leaks, OVERWORLD, () -> home,
                        spec.stay());
            }
        }
        this.collectGarbage("leak check: collect the garbage");
        this.step("leak check: after the dimension changes", () -> {
            leaks.checkAfterDimensionChanges();
            leaks.noteSizes("afterDimensionChanges");
            return true;
        }, 0);
        this.step("leak check: leave the world", () -> {
            var mc = Minecraft.getInstance();
            // As the pause menu's button does; run as a task of the game's, outside this tick, as that button is:
            // leaving waits for the built-in server to stop, drawing frames meanwhile
            mc.schedule(mc.wrapRunnable(() -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE)));
            return true;
        }, 0);
        this.step("leak check: wait for the server to stop", () -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null || mc.player != null || mc.getSingleplayerServer() != null)
                return false;
            for (var thread : Thread.getAllStackTraces().keySet())
                if ("Server thread".equals(thread.getName()) && thread.isAlive())
                    return false;
            // Vanilla's level renderer keeps the last level's sections (and the level, through their last builds)
            // until it next draws a level, when LevelExtractor resets its render data; reset here, as it would be
            // then (see LeakCheck)
            mc.levelRenderer.resetLevelRenderData();
            return true;
        }, SERVER_STOP_SECONDS * TICKS_PER_SECOND);
        this.collectGarbage("leak check: collect the garbage again");
        this.step("leak check: after leaving", () -> {
            leaks.checkAfterLeaving();
            leaks.noteSizes("afterLeaving");
            this.manifest.add("leakCheck", leaks.finish(this.results, spec.heapDump()));
            return true;
        }, 0);
    }

    /**
     * To a dimension, at a place, then a stay there once the player is in it
     */
    private void travel(String name, LeakCheck leaks, String dimension, java.util.function.Supplier<double[]> where,
                        int staySeconds) {
        var stayed = new int[1];
        this.step(name, () -> {
            var at = where.get();
            this.serverCommand(String.format(Locale.ROOT, "execute in %s run tp @a %.2f %.2f %.2f",
                    dimension, at[0], at[1], at[2]));
            return true;
        }, 0);
        this.step(name + ": stay", () -> {
            var mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.player.level() != mc.level || mc.gui.screen() != null
                    || !mc.level.dimension().identifier().toString().equals(dimension))
                return false;
            if (stayed[0] == 0)
                leaks.followServer(server());
            return ++stayed[0] >= staySeconds * TICKS_PER_SECOND;
        }, (ARRIVE_SECONDS + staySeconds) * TICKS_PER_SECOND);
    }

    /**
     * Collects the garbage once a second for {@link #COLLECT_SECONDS}
     */
    private void collectGarbage(String name) {
        var ticks = new int[1];
        this.step(name, () -> {
            if (ticks[0]++ % TICKS_PER_SECOND == 0)
                LeakCheck.collect();
            return ticks[0] >= COLLECT_SECONDS * TICKS_PER_SECOND;
        }, 0);
    }

    /**
     * The window's size, remembered so a run of the same size as the last doesn't resize it again
     */
    private void setWindow(int width, int height) {
        Minecraft.getInstance().getWindow().setWindowed(width, height);
        this.windowWidth = width;
        this.windowHeight = height;
    }

    private void queueRun(int index, Scenario.Run run) {
        var scene = this.scenario.scenes().get(run.scene());
        var result = new JsonObject();
        var tag = String.format(Locale.ROOT, "%02d-%s", index + 1, run.label());
        result.addProperty("index", index + 1);
        result.addProperty("label", run.label());
        result.addProperty("scene", run.scene());
        var settings = new JsonObject();
        run.settings().forEach(settings::add);
        result.add("settings", settings);

        var arrival = new Object() {
            @Nullable CompletableFuture<SceneLocations.Location> found;
            @Nullable SceneLocations.Location location;
            @Nullable CompletableFuture<Boolean> loaded;
            int shotTick;
            boolean shot;
            boolean recorded;
            // The step's tick the recording started at (the first recording since the game started waits longer), and
            // how many of the scene's timed commands have run
            int recordingTick;
            int timedRun;
        };

        this.step(tag + ": settings", () -> {
            var config = ContainerManager.resolve(Configuration.class);
            var problems = config.applyPreset(this.baseline);
            problems += config.applyPreset(new ConfigPreset(run.label(), null, null, false, run.settings()));
            if (problems > 0)
                throw new IllegalStateException(problems + " settings didn't apply (see the log)");
            // The last scene's /dsweather holds go with it: on 1.12.2 a ground fog held at 100% carried into the runs
            // after it (the fog's field then asked no biomes). This scene's commands, run on arriving, set its own again
            WeatherCommandHandler.releaseHolds();
            SeasonCommandHandler.releaseHold();
            // The run's window size, or the scenario's again after a run that had its own
            var width = run.width().isPresent() ? run.width() : this.scenario.width();
            var height = run.height().isPresent() ? run.height() : this.scenario.height();
            if (width.isPresent() && height.isPresent() && (width.getAsInt() != this.windowWidth || height.getAsInt() != this.windowHeight))
                this.setWindow(width.getAsInt(), height.getAsInt());
            // The run's render distance, or the scenario's, or the session's own again
            var distance = run.renderDistance().orElse(this.scenario.renderDistance().orElse(this.sessionRenderDistance));
            var renderDistance = Minecraft.getInstance().options.renderDistance();
            if (distance > 0 && renderDistance.get() != distance)
                renderDistance.set(distance);
            result.addProperty("started", LocalDateTime.now().toString());
            // In the manifest from the start, so a run that fails says how far it got
            this.runResults.add(result);
            return true;
        }, 0);
        this.step(tag + ": find the scene", () -> {
            if (arrival.found == null) {
                var found = this.sceneLocation(run.scene(), scene, result);
                // Arriving to one side of the place, if the scene says so: its ground loaded before its commands run
                if (scene.offsetX() != 0 || scene.offsetZ() != 0) {
                    var server = server();
                    found = found.thenCompose(l -> server.submit(() -> SceneFinder.offset(levelOf(server, l.dimension()), l, scene.offsetX(), scene.offsetZ())));
                }
                arrival.found = found;
            }
            if (!arrival.found.isDone())
                return false;
            arrival.location = arrival.found.join();
            result.add("location", locationJson(arrival.location));
            return true;
        }, FIND_SECONDS * TICKS_PER_SECOND);
        this.step(tag + ": go there", () -> {
            // The last scene is over: flying on would keep the player from arriving at this one
            this.flySpeed = 0D;
            var l = arrival.location;
            float yaw = scene.yaw() != null ? scene.yaw() : l.yaw();
            float pitch = scene.pitch() != null ? scene.pitch() : l.pitch();
            this.serverCommand(String.format(Locale.ROOT, "execute in %s run tp @a %.3f %.3f %.3f %.2f %.2f",
                    l.dimension(), l.x(), l.y(), l.z(), yaw, pitch));
            return true;
        }, 0);
        this.step(tag + ": arrive", () -> {
            var player = Minecraft.getInstance().player;
            var l = arrival.location;
            // Across, within two blocks; up and down, within a few, as a player put over open water sinks into it
            if (player == null || Mth.lengthSquared(player.getX() - l.x(), player.getZ() - l.z()) > 4 || Math.abs(player.getY() - l.y()) > ARRIVE_DRIFT)
                return false;
            // The scene's commands need the ground around loaded on the server: a fill, setblock or summon where it
            // isn't fails, and under execute as @a it fails without a word
            if (arrival.loaded == null || (arrival.loaded.isDone() && !arrival.loaded.join()))
                arrival.loaded = server().submit(ScenarioRunner::sceneLoaded);
            if (!arrival.loaded.isDone() || !arrival.loaded.join())
                return false;
            for (var command : scene.commands())
                this.command(command);
            return true;
        }, ARRIVE_SECONDS * TICKS_PER_SECOND);
        this.step(tag + ": wait for the terrain", () -> {
            if (this.stepTicks < SETTLE_SECONDS * TICKS_PER_SECOND)
                return false;
            if (Minecraft.getInstance().levelRenderer.hasRenderedAllSections())
                return true;
            if (this.stepTicks >= DRAWN_SECONDS * TICKS_PER_SECOND) {
                // Recorded anyway, and said so: some scenes keep sections changing (flowing water)
                result.addProperty("terrainNotSettled", true);
                return true;
            }
            return false;
        }, 0);
        this.step(tag + ": warm up", () -> {
            if (this.stepTicks == 1)
                for (var command : scene.settledCommands())
                    this.command(command);
            // Boats go around where the player stands
            if (this.stepTicks == 1) {
                this.boatSpeed = scene.boatSpeed();
                this.flySpeed = scene.flySpeed();
                this.boatMiddle = Minecraft.getInstance().player.position();
                // Which run this is, for anyone watching or listening (rain-surfaces.json is listened to)
                var said = Component.literal(String.format(Locale.ROOT, "Bench %d/%d: %s", index + 1, this.scenario.order().size(),
                        run.caption().equals(run.label()) ? run.label() : run.label() + " (" + run.caption() + ")"));
                // Under the recording's line on screen, through the warm-up and the recording
                Profiler.setCaption(run.caption());
                Minecraft.getInstance().player.sendSystemMessage(said);
                Minecraft.getInstance().player.sendOverlayMessage(said);
            }
            // The sounds from here, where the player is once the commands have moved them; and whether they can be heard
            // and processed: a sound whose volume works out to 0 isn't played
            if (this.stepTicks == 1 && !scene.sounds().isEmpty()) {
                var mc = Minecraft.getInstance();
                this.sounds = new BenchSounds(scene.sounds(), mc.player.getEyePosition());
                result.addProperty("enhancedSounds", EnhancedSoundProcessor.isAvailable());
                if (mc.options.getFinalSoundSourceVolume(SoundSource.BLOCKS) <= 0)
                    result.addProperty("soundsMuted", true);
            }
            return this.stepTicks >= this.scenario.warmup() * TICKS_PER_SECOND;
        }, 0);
        this.step(tag + ": record", () -> {
            if (this.stepTicks == 1) {
                var profile = profileScene(scene.profile());
                var said = Profiler.start(profile, this.scenario.record(), zip -> {
                    arrival.recorded = true;
                    this.keepRecording(zip, tag, result);
                });
                if (Profiler.state() == Profiler.State.IDLE)
                    throw new IllegalStateException("the profile didn't start: " + said.stream().map(c -> c.getString()).toList());
                return false;
            }
            // The scene's timed commands, counted from when the recording started, each listed in the manifest
            if (arrival.recordingTick == 0 && Profiler.state() == Profiler.State.RECORDING)
                arrival.recordingTick = this.stepTicks;
            while (arrival.recordingTick > 0 && arrival.timedRun < scene.recordCommands().size()) {
                var timed = scene.recordCommands().get(arrival.timedRun);
                if (this.stepTicks - arrival.recordingTick < Math.round(timed.seconds() * TICKS_PER_SECOND))
                    break;
                for (var command : timed.commands())
                    this.command(command);
                var ran = new JsonObject();
                ran.addProperty("at", timed.seconds());
                ran.addProperty("tick", this.stepTicks - arrival.recordingTick);
                if (!result.has("recordCommands"))
                    result.add("recordCommands", new JsonArray());
                result.getAsJsonArray("recordCommands").add(ran);
                arrival.timedRun++;
            }
            // The screenshot as recording starts, without the HUD (chat, the profile's indicator): hidden for a couple of
            // ticks, so a frame is drawn without it, then taken and the HUD shown again. The scene's shot commands run
            // as the HUD is hidden, and the shot waits their delay
            if (this.scenario.screenshot() && !arrival.shot && Profiler.state() == Profiler.State.RECORDING) {
                var hud = Minecraft.getInstance().gui.hud;
                if (arrival.shotTick == 0) {
                    arrival.shotTick = this.stepTicks;
                    if (!hud.isHidden())
                        hud.toggle();
                    for (var command : scene.shotCommands())
                        this.command(command);
                } else if (this.stepTicks >= arrival.shotTick + Math.max(2, scene.shotDelay())) {
                    this.screenshot(tag, result);
                    if (hud.isHidden())
                        hud.toggle();
                    arrival.shot = true;
                }
            }
            if (!arrival.recorded)
                return false;
            if (this.sounds != null) {
                result.addProperty("soundsPlayed", this.sounds.played());
                this.stopSounds();
            }
            result.addProperty("finished", LocalDateTime.now().toString());
            this.writeManifest();
            return true;
        }, (this.scenario.record() + 120) * TICKS_PER_SECOND);
    }

    /**
     * Where a scene is: remembered this session, or in the world (checked that it is still in its biome, unless
     * marked), or found by its biome and remembered; on the server's thread
     */
    private CompletableFuture<SceneLocations.Location> sceneLocation(String name, Scenario.Scene scene, JsonObject result) {
        var known = this.sessionScenes.get(name);
        if (known != null)
            return CompletableFuture.completedFuture(known);
        var server = server();
        var remembered = this.locations.get(name);
        return server.submit(() -> {
            var level = levelOf(server, scene.dimension() != null ? scene.dimension() : OVERWORLD);
            // A place remembered in another dimension (the scene's has changed) is found again
            if (remembered != null && remembered.dimension().equals(level.dimension().identifier().toString())
                    && (remembered.marked() || SceneFinder.stillThere(level, remembered))) {
                result.addProperty("how", remembered.marked() ? "marked" : "remembered");
                return remembered;
            }
            if (scene.biome() == null)
                throw new IllegalStateException("scene '" + name + "' has no biome to find it by: mark it with /dsbench mark " + name);
            result.addProperty("how", remembered == null ? "found" : "found again (its biome had moved)");
            var found = SceneFinder.find(level, scene.biome(), FIND_FROM);
            try {
                this.locations.put(name, found, server.getWorldGenSettings().options().seed());
            } catch (IOException e) {
                Library.LOGGER.warn("Bench: unable to remember scene %s: %s", name, e);
            }
            return found;
        }).thenApply(location -> {
            this.sessionScenes.put(name, location);
            return location;
        });
    }

    private void keepRecording(@Nullable Path zip, String tag, JsonObject result) {
        if (zip == null) {
            result.addProperty("error", "the profile couldn't be made (see the log)");
            return;
        }
        try {
            var kept = this.results.resolve(tag + "-" + zip.getFileName());
            Files.move(zip, kept, StandardCopyOption.REPLACE_EXISTING);
            result.addProperty("recording", kept.getFileName().toString());
        } catch (IOException e) {
            result.addProperty("recording", zip.toAbsolutePath().toString());
        }
    }

    private void screenshot(String tag, JsonObject result) {
        var name = tag + ".png";
        // Written to <results>/screenshots
        Screenshot.grab(this.results.toFile(), name, Minecraft.getInstance().gameRenderer.mainRenderTarget(), 1, message -> {});
        result.addProperty("screenshot", "screenshots/" + name);
    }

    private static ProfileScene profileScene(String name) {
        for (var scene : ProfileScene.values())
            if (scene.commandName().equals(name))
                return scene;
        throw new IllegalArgumentException("no /dsprofile scene " + name);
    }

    /**
     * Runs a command as the player would type it: the server's on the server, with its full permission, as the
     * player and where they are; anything else (the mod's own) on the client
     */
    private void command(String command) {
        var text = command.startsWith("/") ? command.substring(1) : command;
        var root = text.split(" ", 2)[0];
        if (server().getCommands().getDispatcher().getRoot().getChild(root) != null)
            this.serverCommand(text, true);
        else
            Minecraft.getInstance().player.connection.sendCommand(text);
    }

    /**
     * Whether the ground within {@link #SCENE_REACH} of the player is loaded and ticking entities on the server, so
     * a scene's commands can build and summon there; on the server's thread
     */
    private static boolean sceneLoaded() {
        var players = server().getPlayerList().getPlayers();
        if (players.isEmpty())
            return false;
        var player = players.getFirst();
        var level = player.level();
        var center = player.blockPosition();
        for (int dx = -SCENE_REACH; dx <= SCENE_REACH; dx += SCENE_REACH)
            for (int dz = -SCENE_REACH; dz <= SCENE_REACH; dz += SCENE_REACH)
                if (!level.isPositionEntityTicking(center.offset(dx, 0, dz)))
                    return false;
        return true;
    }

    private void serverCommand(String command) {
        this.serverCommand(command, false);
    }

    /**
     * Runs a command on the server with its full permission, as the player and where they are if {@code asPlayer}.
     * One that fails is logged and listed in the manifest, unless all it said was that it had nothing to change (a
     * fill that builds a scene, on the scene's next run): its messages come back here, where under
     * {@code execute as @a} they were lost, and a fill above the build limit failed without a word
     */
    private void serverCommand(String command, boolean asPlayer) {
        var server = server();
        server.execute(() -> {
            var said = new ArrayList<Component>();
            var failed = new boolean[1];
            var source = server.createCommandSourceStack()
                    .withSource(new MessageCatcher(said))
                    .withCallback((success, result) -> failed[0] |= !success);
            var players = server.getPlayerList().getPlayers();
            if (asPlayer && !players.isEmpty()) {
                var player = players.getFirst();
                source = source.withEntity(player).withLevel(player.level()).withPosition(player.position())
                        .withRotation(player.getRotationVector());
            }
            server.getCommands().performPrefixedCommand(source, command);
            if (failed[0] && !nothingToChange(said) && this.commandFailures.add(command))
                Library.LOGGER.warn("Bench: command failed: %s (%s)", command,
                        said.stream().map(Component::getString).collect(Collectors.joining("; ")));
        });
    }

    /**
     * Whether a failed command said only that it found nothing to change
     */
    static boolean nothingToChange(List<Component> said) {
        if (said.isEmpty())
            return false;
        for (var message : said) {
            var keys = new ArrayList<String>();
            translationKeys(message, keys);
            if (keys.stream().noneMatch(NOTHING_TO_CHANGE::contains))
                return false;
        }
        return true;
    }

    private static void translationKeys(Component component, List<String> into) {
        if (component.getContents() instanceof TranslatableContents translatable)
            into.add(translatable.getKey());
        for (var sibling : component.getSiblings())
            translationKeys(sibling, into);
    }

    /**
     * Takes the messages a command sends its source, failures only
     */
    private record MessageCatcher(List<Component> said) implements CommandSource {
        @Override
        public void sendSystemMessage(@NotNull Component message) {
            this.said.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return false;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    private static final String OVERWORLD = "minecraft:overworld";

    /**
     * The server's level for a dimension's name
     *
     * @throws IllegalArgumentException if the world has no such dimension
     */
    private static ServerLevel levelOf(MinecraftServer server, String dimension) {
        var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension)));
        if (level == null)
            throw new IllegalArgumentException("this world has no dimension " + dimension);
        return level;
    }

    private static MinecraftServer server() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null)
            throw new IllegalStateException("no single player world open");
        return server;
    }

    private static JsonObject locationJson(SceneLocations.Location l) {
        var json = new JsonObject();
        json.addProperty("biome", l.biome());
        json.addProperty("dimension", l.dimension());
        var pos = new JsonArray();
        pos.add(l.x());
        pos.add(l.y());
        pos.add(l.z());
        json.add("pos", pos);
        json.addProperty("yaw", l.yaw());
        json.addProperty("pitch", l.pitch());
        json.addProperty("biomeShare", l.biomeShare());
        return json;
    }

    // Where a session keeps the settings it started with until it has put them back: one killed or crashed partway
    // leaves its last run's in the config, every effect off perhaps, which the next session would take as its starting
    // point without a word
    private Path settingsToRestore() {
        return this.results.getParent().resolve(SETTINGS_TO_RESTORE);
    }

    /**
     * Puts back what a session that never finished left changed
     */
    private void recoverSettings(Configuration config) {
        var file = this.settingsToRestore();
        if (!Files.exists(file))
            return;
        try {
            var values = new LinkedHashMap<String, JsonElement>();
            JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject().asMap().forEach(values::put);
            config.applyPreset(new ConfigPreset("unfinished session", null, null, false, values));
            Library.LOGGER.warn("Bench: a session didn't finish; put its %d settings back", values.size());
        } catch (IOException | RuntimeException e) {
            Library.LOGGER.warn("Bench: unable to put back the settings of a session that didn't finish: %s", e);
        }
    }

    private void keepBaseline() {
        var values = new JsonObject();
        this.baseline.values().forEach(values::add);
        try {
            Files.writeString(this.settingsToRestore(), values.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Library.LOGGER.warn("Bench: unable to write %s: %s", this.settingsToRestore(), e);
        }
    }

    /**
     * Puts the settings back, writes the manifest and closes the game
     */
    private void finish(@Nullable Exception failure) {
        if (this.finished)
            return;
        this.finished = true;
        Profiler.setCaption(null);
        this.stopSounds();
        try {
            WeatherCommandHandler.releaseHolds();
            SeasonCommandHandler.releaseHold();
        } catch (Exception e) {
            Library.LOGGER.warn("Bench: unable to let the /dsweather and /dsseason holds go: %s", e);
        }
        // The render distance a run set, back to the session's, so the next scenario isn't drawn farther
        if (this.sessionRenderDistance > 0 && Minecraft.getInstance().options.renderDistance().get() != this.sessionRenderDistance) {
            Minecraft.getInstance().options.renderDistance().set(this.sessionRenderDistance);
            Minecraft.getInstance().options.save();
        }
        if (this.baseline != null) {
            try {
                ContainerManager.resolve(Configuration.class).applyPreset(this.baseline);
            } catch (Exception e) {
                Library.LOGGER.warn("Bench: unable to put the settings back: %s", e);
            }
            try {
                Files.deleteIfExists(this.settingsToRestore());
            } catch (IOException e) {
                Library.LOGGER.warn("Bench: unable to remove %s: %s", this.settingsToRestore(), e);
            }
        }
        if (failure != null)
            this.manifest.addProperty("error", (this.current == null ? "" : this.current.name() + ": ") + failure);
        this.manifest.addProperty("finished", failure == null);
        this.manifest.addProperty("ended", LocalDateTime.now().toString());
        this.writeManifest();
        Library.LOGGER.info("Bench: %s; results in %s", failure == null ? "done" : "failed", this.results);
        DevExit.setExitCode(failure == null ? 0 : 1);
        Minecraft.getInstance().stop();
        // The game closes its window, but threads of other mods' can hold the JVM open after (Architectury's pools on
        // 26.2), and an unattended run would never end: everything is written by now
        var watchdog = new Thread(() -> {
            try {
                Thread.sleep(SHUTDOWN_GRACE_SECONDS * 1000L);
            } catch (InterruptedException e) {
                return;
            }
            Library.LOGGER.warn("Bench: the game hasn't exited %d seconds after closing; ending it", SHUTDOWN_GRACE_SECONDS);
            Runtime.getRuntime().halt(failure == null ? 0 : 1);
        }, "dsurround-bench-exit");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private void stopSounds() {
        if (this.sounds != null) {
            this.sounds.stop();
            this.sounds = null;
        }
    }

    private void writeManifest() {
        while (!this.failedCommands.isEmpty())
            this.failedCommands.remove(0);
        this.commandFailures.stream().sorted().forEach(this.failedCommands::add);
        try {
            Files.writeString(this.results.resolve("manifest.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(this.manifest), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Library.LOGGER.error(e, "Bench: unable to write the manifest");
        }
    }

    /**
     * The mods loaded that draw in the game's place, id@version (Sodium builds and draws the terrain, Iris and Oculus
     * draw with shader packs): their frame times don't compare with the game's own, and a chain run with one
     * (scripts/bench-chain.py --gradle-arg=-Psodium) puts its results beside those without. Empty: the game's own.
     */
    private static JsonArray renderingMods() {
        var mods = new JsonArray();
        for (var id : RENDERING_MODS) {
            var mod = Platform.isModLoaded(id) ? Platform.getMod(id) : null;
            if (mod != null)
                mods.add(id + "@" + mod.getVersion());
        }
        return mods;
    }

    /**
     * A manifest saying the scenario couldn't even be read, so whoever waits for one isn't left waiting
     */
    private static void writeFailure(Path resultsRoot, Path file, Exception e) {
        try {
            var folder = resultsRoot.resolve("failed-" + LocalDateTime.now().format(STAMP));
            Files.createDirectories(folder);
            var json = new JsonObject();
            json.addProperty("scenario", file.toAbsolutePath().toString());
            json.addProperty("finished", false);
            json.addProperty("error", "unable to read the scenario: " + e);
            Files.writeString(folder.resolve("manifest.json"), new GsonBuilder().setPrettyPrinting().create().toJson(json), StandardCharsets.UTF_8);
            Files.writeString(resultsRoot.resolve("latest.txt"), folder.toAbsolutePath().toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // Nothing more can be done; the log has it
        }
    }
}
