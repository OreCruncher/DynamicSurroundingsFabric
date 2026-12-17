// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jdk.jfr.EventType;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.AuroraQuality;
import org.orecruncher.dsurround.effects.RenderTimers;
import org.orecruncher.dsurround.effects.aurora.Aurora;
import org.orecruncher.dsurround.effects.aurora.RealisticAurora;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.mixinutils.OptionalHook;
import org.orecruncher.dsurround.lib.random.Randomizer;
import org.orecruncher.dsurround.lib.seasons.compat.VanillaSeasons;
import org.orecruncher.dsurround.lib.threading.RecordingLog;
import org.orecruncher.dsurround.runtime.oracle.ILevelOracle;
import org.orecruncher.dsurround.testing.Fakes;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for /dsprofile: its scenes are complete, its files are named and pruned as they should be, a recording is
 * written with nothing private in it, and nothing outside it needs the {@code jdk.jfr} module, which a player's Java may
 * not have.
 */
public class ProfilingTests {

    // The render timers belong to effects whose shaders take their ids from Constants, which needs the game's registries
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @TempDir
    Path folder;

    private static JsonObject english() throws IOException {
        try (var in = Objects.requireNonNull(ProfilingTests.class.getResourceAsStream("/assets/dsurround/lang/en_us.json"))) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    // ---- The scenes and files

    @Test
    void everySceneSaysWhatItIs() throws IOException {
        var english = english();
        for (var scene : ProfileScene.values()) {
            assertTrue(english.has(scene.translationKey() + ".what"), scene.name());
            assertTrue(english.has(scene.translationKey() + ".tip"), scene.name());
            assertTrue(scene.settle() > 0, scene.name());
            for (var command : scene.commands())
                assertFalse(command.startsWith("/"), scene + ": " + command);
        }
    }

    @Test
    void theFirstRecordingSinceTheGameStartedWaitsLongerForJfrToWarmUp() {
        for (var scene : ProfileScene.values()) {
            assertEquals(scene.settle() + Profiler.WARM_UP_SECONDS, Profiler.settle(scene, false), scene.name());
            assertEquals(scene.settle(), Profiler.settle(scene, true), scene.name());
        }
    }

    @Test
    void theGeneralSceneChangesNothing() {
        // No settings held, no server commands: the game as it is
        assertTrue(ProfileScene.GENERAL.commands().isEmpty());
        assertDoesNotThrow(() -> ProfileScene.GENERAL.setUp().run());
    }

    @Test
    void filesAreNamedForTheirSceneAndTime() {
        assertEquals("dsurround-ground_fog-20261017-091502.jfr",
                ProfileFiles.name(ProfileScene.GROUND_FOG, LocalDateTime.of(2026, 10, 17, 9, 15, 2)));
    }

    @Test
    void onlyTheNewestAreKept() throws IOException {
        // Twelve zipped recordings a minute apart, the newest left unzipped, one recording and one zip left half
        // written, and a file of the player's own
        for (int i = 0; i < 13; i++) {
            var extension = i == 12 ? ".jfr" : ".zip";
            var file = Files.writeString(this.folder.resolve("dsurround-general-2026101709%02d00%s".formatted(i, extension)), "x");
            Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000L + i * 60_000L));
        }
        Files.writeString(this.folder.resolve("dsurround-aurora-20261017-100000.jfr" + ProfileFiles.UNFINISHED), "x");
        Files.writeString(this.folder.resolve("dsurround-aurora-20261017-100000.zip" + ProfileFiles.UNFINISHED), "x");
        Files.writeString(this.folder.resolve("notes.txt"), "mine");

        var deleted = ProfileFiles.prune(this.folder, ProfileFiles.KEPT, new RecordingLog());

        assertEquals(5, deleted);
        try (Stream<Path> left = Files.list(this.folder)) {
            var names = left.map(p -> p.getFileName().toString()).sorted().toList();
            assertEquals(ProfileFiles.KEPT + 1, names.size());
            assertTrue(names.contains("notes.txt"));
            assertTrue(names.contains("dsurround-general-20261017091200.jfr"), names.toString());
            // The oldest three went
            for (int i = 0; i < 3; i++)
                assertFalse(names.contains("dsurround-general-2026101709%02d00.zip".formatted(i)), names.toString());
            assertTrue(names.stream().noneMatch(n -> n.endsWith(ProfileFiles.UNFINISHED)));
        }
    }

    @Test
    void aRecordingIsZipped() throws IOException {
        var recording = this.folder.resolve(ProfileFiles.name(ProfileScene.FROST, LocalDateTime.of(2026, 10, 17, 11, 18, 31)));
        var random = Randomizer.create(7);
        var content = new byte[100_000];
        for (int i = 0; i < content.length; i++)
            content[i] = (byte) random.nextInt(256);
        Files.write(recording, content);

        var zip = ProfileFiles.zip(recording, null);

        assertEquals("dsurround-frost-20261017-111831.zip", zip.getFileName().toString());
        assertFalse(Files.exists(recording), "the recording is left beside its zip");
        try (Stream<Path> left = Files.list(this.folder)) {
            assertEquals(List.of(zip), left.toList());
        }
        try (var in = new ZipInputStream(Files.newInputStream(zip))) {
            var entry = in.getNextEntry();
            assertNotNull(entry);
            assertEquals("dsurround-frost-20261017-111831.jfr", entry.getName());
            assertArrayEquals(content, in.readAllBytes());
            assertNull(in.getNextEntry(), "one file in it");
        }
    }

    @Test
    void aRecordingIsZippedWithItsSummary() throws IOException {
        var recording = this.folder.resolve(ProfileFiles.name(ProfileScene.WEATHER, LocalDateTime.of(2026, 10, 27, 9, 16, 8)));
        Files.write(recording, new byte[]{1, 2, 3});

        var zip = ProfileFiles.zip(recording, "Dynamic Surroundings profile: storm");

        try (var in = new ZipInputStream(Files.newInputStream(zip))) {
            assertEquals("dsurround-weather-20261027-091608.jfr", Objects.requireNonNull(in.getNextEntry()).getName());
            assertArrayEquals(new byte[]{1, 2, 3}, in.readAllBytes());
            assertEquals("dsurround-weather-20261027-091608.txt", Objects.requireNonNull(in.getNextEntry()).getName());
            assertEquals("Dynamic Surroundings profile: storm", new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertNull(in.getNextEntry());
        }
    }

    @Test
    void aMissingFolderIsNothingToPrune() {
        assertEquals(0, ProfileFiles.prune(this.folder.resolve("absent"), ProfileFiles.KEPT, new RecordingLog()));
    }

    @Test
    void theTimersAreNamedOnce() {
        var names = new HashSet<String>();
        for (var timer : RenderTimers.ALL)
            assertTrue(names.add(timer.name()), "twice: " + timer.name());
    }

    // ---- Recording

    @Test
    void flightRecorderIsHere() {
        // The JDK the tests run on has it; a player's Java may not, which isAvailable reports rather than fails on
        assertTrue(Profiler.isAvailable());
    }

    // As the render thread captures it in the game, which tests can't: there is no OpenGL here
    static ProfileEnvironment environment() {
        return new ProfileEnvironment("Dynamic Surroundings 26.2-0.4.7 (Fabric)", 42, "Test GPU/PCIe/SSE2", "Test Vendor",
                "discrete", "4.6.0 Test Driver 1.2.3", "OpenGL", "fabulous, improved transparency on", false, 12,
                3840, 2160, 260, false, "clientPotato", ProfileEnvironment.javaRuntime(), ProfileEnvironment.operatingSystem(),
                List.of(new ProfileFeature(ProfileFeature.HOOK, "DYNAMIC_CLOUDS", "MISSING", false),
                        new ProfileFeature(ProfileFeature.SETTING, "weatherOptions.precipitation.enableDustStorms", "true", true)),
                ProfileMod.of(Map.of("dsurround", "26.2-0.4.7", "fabricloader", "0.18.4", "minecraft", "26.2")));
    }

    @Test
    void modsAreSortedById() {
        var mods = ProfileMod.of(Map.of("sodium", "0.7.0", "architectury", "22.0.5", "minecraft", "26.3"));
        assertEquals(List.of(new ProfileMod("architectury", "22.0.5"), new ProfileMod("minecraft", "26.3"),
                new ProfileMod("sodium", "0.7.0")), mods);
    }

    @Test
    void aModsMetadataIsCleaned() {
        // Versions are the mod's own text: nothing that could be a path, no control characters, nothing endless
        assertEquals("1.0.0+mc26.3-beta.2", ProfileMod.clean("1.0.0+mc26.3-beta.2"));
        assertEquals("C??Users?someone?mods", ProfileMod.clean("C:\\Users\\someone\\mods"));
        assertEquals("?home?someone", ProfileMod.clean("/home/someone"));
        assertEquals("1.0?2", ProfileMod.clean("1.0\n2"));
        assertEquals("?", ProfileMod.clean(""));
        assertEquals("?", ProfileMod.clean(null));
        assertEquals(ProfileMod.MAX_LENGTH, ProfileMod.clean("9".repeat(500)).length());
    }

    @Test
    void aRecordingNamesTheMods() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var environment = environment();
        ProfileRecording.record(file, Duration.ofSeconds(1), environment);

        var mods = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Mod"))
                .map(e -> new ProfileMod(e.getString("id"), e.getString("version")))
                .toList();
        assertEquals(environment.modList(), mods);
    }

    private static List<ProfileFeature> features(Configuration config) {
        return ProfileFeature.of(config,
                hook -> hook == OptionalHook.DYNAMIC_CLOUDS ? OptionalHook.Status.MISSING : OptionalHook.Status.APPLIED,
                conflict -> conflict == FeatureConflict.PARTICLE_WEATHER ? Optional.of("particlerain") : Optional.empty());
    }

    private static ProfileFeature named(List<ProfileFeature> features, String name) {
        return features.stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow(() -> new AssertionError(name));
    }

    @Test
    void theFeaturesSayWhatIsOffAndWhatWasChanged() {
        var config = new Configuration();
        config.weatherOptions.precipitation.enableDustStorms = false;
        config.entityEffects.entityEffectRange = 16;
        var features = features(config);

        assertEquals(new ProfileFeature(ProfileFeature.HOOK, "DYNAMIC_CLOUDS", "MISSING", false), named(features, "DYNAMIC_CLOUDS"));
        assertEquals(new ProfileFeature(ProfileFeature.HOOK, "LIGHTNING_BOLTS", "APPLIED", true), named(features, "LIGHTNING_BOLTS"));
        assertEquals(new ProfileFeature(ProfileFeature.CONFLICT, "PARTICLE_WEATHER", "off (particlerain installed)", false),
                named(features, "PARTICLE_WEATHER"));
        assertEquals(new ProfileFeature(ProfileFeature.CONFLICT, "RAIN_RIPPLES", "on", true), named(features, "RAIN_RIPPLES"));
        assertEquals(new ProfileFeature(ProfileFeature.SETTING, "weatherOptions.precipitation.enableDustStorms", "false", false),
                named(features, "weatherOptions.precipitation.enableDustStorms"));
        assertEquals(new ProfileFeature(ProfileFeature.SETTING, "entityEffects.entityEffectRange", "16", false),
                named(features, "entityEffects.entityEffectRange"));
        assertTrue(named(features, "weatherOptions.sky.enableDynamicClouds").usual());
        // Every setting is named by its group, and every hook and conflict is there
        assertTrue(features.stream().filter(f -> f.kind().equals(ProfileFeature.SETTING)).allMatch(f -> f.name().contains(".")));
        assertEquals(OptionalHook.values().length, features.stream().filter(f -> f.kind().equals(ProfileFeature.HOOK)).count());
        assertEquals(FeatureConflict.values().length, features.stream().filter(f -> f.kind().equals(ProfileFeature.CONFLICT)).count());
    }

    @Test
    void theFeaturesHoldNoText() {
        // A text setting could hold anything a player typed: only switches, numbers and choices are written
        for (var feature : features(new Configuration()))
            if (feature.kind().equals(ProfileFeature.SETTING))
                assertTrue(feature.state().matches("true|false|-?[\\d.E-]+|[A-Z0-9_]+"), feature.name() + " = " + feature.state());
    }

    @Test
    void theAllowedEventsAreKnownAndNoneIsPrivate() {
        // A misspelled name would leave that event out without a word: each of the JDK's is one this Java has
        var known = FlightRecorder.getFlightRecorder().getEventTypes().stream().map(EventType::getName).collect(Collectors.toSet());
        for (var type : ProfileRecording.ALLOWED) {
            assertFalse(ProfileRecording.PRIVATE.contains(type), type + " is allowed and private");
            if (type.startsWith("jdk."))
                assertTrue(known.contains(type), type + " isn't an event type");
        }
        assertTrue(ProfileRecording.isAllowed("dsurround.Frames"));
        assertFalse(ProfileRecording.isAllowed("minecraft.NetworkSummary"));
        assertFalse(ProfileRecording.isAllowed("othermod.WorldName"));
    }

    @Test
    void aRecordingIsWrittenWithNothingPrivate() throws Exception {
        var file = this.folder.resolve("test.jfr");
        ProfileRecording.record(file, Duration.ofSeconds(2), environment());
        assertTrue(Files.size(file) > 0);
        assertFalse(Files.exists(this.folder.resolve("test.jfr" + ProfileFiles.UNFINISHED)), "the unfinished file is left");

        try (var recording = new RecordingFile(file)) {
            // The mod's event is there, the JDK's allowed ones still come through, and nothing not allowed
            var types = recording.readEventTypes();
            assertTrue(types.stream().anyMatch(type -> type.getName().equals("dsurround.RenderTimer")));
            var recorded = new HashSet<String>();
            while (recording.hasMoreEvents()) {
                var name = recording.readEvent().getEventType().getName();
                assertTrue(ProfileRecording.isAllowed(name), "recorded " + name);
                assertFalse(ProfileRecording.PRIVATE.contains(name), "recorded " + name);
                recorded.add(name);
            }
            assertTrue(recorded.contains("jdk.CPULoad"), "no JDK events: " + recorded);
        }

        // Nor anything that names the player's account, folders or machine, anywhere in the file
        var content = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
        var userName = System.getProperty("user.name");
        var personal = Stream.of(userName, System.getProperty("user.home"), System.getenv("COMPUTERNAME"),
                        System.getenv("HOSTNAME"), System.getenv("USERNAME"))
                .filter(Objects::nonNull).filter(s -> s.length() >= 3).toList();
        for (var text : personal)
            assertFalse(content.contains(text), "the recording holds \"" + text + "\"");
    }

    @Test
    void aRecordingSaysWhatItWasMadeOn() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var environment = environment();
        ProfileRecording.record(file, Duration.ofSeconds(1), environment);

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Environment"))
                .toList();
        assertEquals(1, events.size(), "written once");
        var event = events.getFirst();
        assertEquals(environment.mod(), event.getString("mod"));
        assertEquals(environment.mods(), event.getInt("mods"));
        assertEquals(environment.gpu(), event.getString("gpu"));
        assertEquals(environment.gpuVendor(), event.getString("gpuVendor"));
        assertEquals(environment.gpuType(), event.getString("gpuType"));
        assertEquals(environment.driver(), event.getString("driver"));
        assertEquals(environment.backend(), event.getString("backend"));
        assertEquals(environment.graphics(), event.getString("graphics"));
        assertEquals(environment.shaderPack(), event.getBoolean("shaderPack"));
        assertEquals(environment.renderDistance(), event.getInt("renderDistance"));
        assertEquals(environment.width(), event.getInt("width"));
        assertEquals(environment.height(), event.getInt("height"));
        assertEquals(environment.frameRateLimit(), event.getInt("frameRateLimit"));
        assertEquals(environment.vsync(), event.getBoolean("vsync"));
        assertEquals(environment.devRun(), event.getString("devRun"));
        assertEquals(environment.java(), event.getString("java"));
        assertEquals(environment.os(), event.getString("os"));
    }

    @Test
    void aRecordingHasTheHandlersTicks() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(1), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Ticks as the client thread would, until the recording is done; some fall before it starts, and are dropped
        long tick = 0;
        while (recorder.isAlive()) {
            HandlerTicks.ticked(++tick, "Precipitation Handler", 1_500_000L, true);
            HandlerTicks.ticked(tick, "Aurora Handler", 2_000L, false);
            Thread.sleep(50);
        }
        recorder.join();
        long last = tick;

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.HandlerTick"))
                .toList();
        assertFalse(events.isEmpty());
        for (var event : events) {
            var handler = event.getString("handler");
            assertTrue(handler.equals("Precipitation Handler") || handler.equals("Aurora Handler"), handler);
            var precipitation = handler.equals("Precipitation Handler");
            assertEquals(precipitation ? 1_500_000L : 2_000L, event.getLong("time"));
            assertEquals(precipitation, event.getBoolean("ran"));
            assertTrue(event.getLong("tick") > 0 && event.getLong("tick") <= last);
        }
    }

    @Test
    void framesAreSummedUpBySecond() {
        FrameTimes.start();
        try {
            for (int i = 100; i >= 1; i--)
                FrameTimes.add(i);
            var second = FrameTimes.take();
            assertNotNull(second);
            assertEquals(100, second.frames());
            assertEquals(50.5, second.mean(), 1e-6);
            assertEquals(51, second.p50());
            assertEquals(96, second.p95());
            assertEquals(100, second.max());
            // Taken: the next second starts empty
            assertNull(FrameTimes.take());
        } finally {
            FrameTimes.stop();
        }
    }

    @Test
    void aRecordingHasTheFrames() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Frames as the render thread would, until the recording is done; some fall before it starts, and are dropped
        while (recorder.isAlive()) {
            FrameTimes.add(16F);
            Thread.sleep(16);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Frames"))
                .toList();
        assertFalse(events.isEmpty());
        for (var event : events) {
            assertTrue(event.getInt("frames") > 0);
            assertEquals(16, event.getDouble("mean"), 1e-6);
            assertEquals(16, event.getDouble("p95"), 1e-6);
        }
    }

    @Test
    void aRecordingIsSummedUpInAFewLines() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Frames and ticks as the game would make them, until the recording is done
        long tick = 0;
        while (recorder.isAlive()) {
            FrameTimes.add(8F);
            HandlerTicks.ticked(++tick, "Cloud Handler", 200_000L, true);
            Thread.sleep(16);
        }
        recorder.join();

        var text = ProfileSummary.of(file, List.of()).text("storm");
        assertTrue(text.length() <= ProfileSummary.LIMIT, text.length() + " characters");
        assertTrue(text.startsWith("Dynamic Surroundings profile: storm, "), text);
        assertTrue(text.contains("GPU: Test GPU/PCIe/SSE2 (discrete; OpenGL, driver 4.6.0 Test Driver 1.2.3)"), text);
        assertTrue(text.contains("Display: 3840x2160, fabulous, improved transparency on, render distance 12, vsync off, frame limit none, dev run clientPotato"), text);
        assertTrue(text.contains("Frames: 125 fps, mean 8.0 ms"), text);
        assertTrue(text.contains("most: Cloud Handler 0.20"), text);
        assertTrue(text.contains("Hooks not applied: DYNAMIC_CLOUDS"), text);
        assertFalse(text.contains("enableDustStorms"), "settings as they come are left out");
        // Nothing of the player's: it is made from the recording, which has none
        for (var personal : Stream.of(System.getProperty("user.name"), System.getProperty("user.home"))
                .filter(Objects::nonNull).filter(s -> s.length() >= 3).toList())
            assertFalse(text.contains(personal), "the summary holds \"" + personal + "\"");
    }

    @Test
    void aSummaryFitsInADiscordMessage() {
        var summary = new ProfileSummary();
        summary.environment("glRenderer", "A graphics card with a very long name ".repeat(3));
        for (int s = 0; s < 120; s++)
            summary.frame(new ProfileSummary.FrameSecond(60, 16.6, 20, 30, 4, 2));
        for (int i = 0; i < 60; i++)
            summary.timer("Effect number " + i, i / 100D, i / 200D);
        for (int i = 0; i < 200; i++)
            summary.feature(ProfileFeature.SETTING, "someOptions.aSettingWithALongName" + i, "1234", false);

        var text = summary.text("storm");
        assertTrue(text.length() <= ProfileSummary.LIMIT, text.length() + " characters");
        // The costliest effects kept, the rest counted; the settings likewise
        assertTrue(text.contains("Effects (ms GPU/CPU, share of drawing): Effect number 59 "), text);
        assertTrue(text.matches("(?s).*Effects .*\\+\\d+ more.*"), text);
        assertTrue(text.matches("(?s).*Changed: .*\\+\\d+ more"), text);
    }

    @Test
    void theHeadlineIsTheEffectWithTheLargestShare() {
        var summary = new ProfileSummary();
        assertTrue(summary.headline().isEmpty(), "no frames, no headline");
        summary.frame(new ProfileSummary.FrameSecond(100, 10, 12, 14, 4, 2));
        // Half the GPU's drawing, against three quarters of the CPU's
        summary.timer("Ground Fog", 2, 0.1);
        summary.timer("Clouds", 0.1, 1.5);
        summary.timer("- Upload", 0.05, 1.2);

        var headline = summary.headline().orElseThrow();
        assertEquals(100, headline.fps());
        assertEquals("Clouds", headline.effect(), "a part (\"- \") in its effect's time is not an effect of its own");
        assertEquals(0.025, headline.gpuShare(), 1e-9);
        assertEquals(0.75, headline.cpuShare(), 1e-9);
    }

    @Test
    void aPartLongerThanItsEffectIsTimedApart() {
        var summary = new ProfileSummary();
        summary.frame(new ProfileSummary.FrameSecond(100, 10, 12, 14, 4, 2));
        summary.timer("Clouds", 0.36, 0.03);
        summary.timer("- Build", 0.001, 0.18);

        var text = summary.text("weather");
        assertTrue(text.contains("Clouds 0.36/0.03 (9%/2%), Clouds build 0.00/0.18 (0%/9%)"), text);
    }

    @Test
    void aPartIsNamedForItsEffectWhicheverOrderTheyWereRead() {
        // A second's timers share a timestamp, and a recording file hands those back in any order: the part read first
        var summary = new ProfileSummary(List.of("Clouds", "- Build", "Weather", "- Sheets"));
        summary.frame(new ProfileSummary.FrameSecond(100, 10, 12, 14, 4, 2));
        summary.timer("- Sheets", 0.001, 0.25);
        summary.timer("Weather", 0.30, 0.13);
        summary.timer("- Build", 0.001, 0.18);
        summary.timer("Clouds", 0.36, 0.03);

        var text = summary.text("weather");
        assertTrue(text.contains("Weather sheets 0.00/0.25"), text);
        assertTrue(text.contains("Clouds build 0.00/0.18"), text);
    }

    @Test
    void aPartTimedOnceATickIsGivenAsItsTimeAFrame() {
        // The clouds' field is worked out on the tick, not while they are drawn: no part of their drawing time, and
        // 0.18 ms a tick at 100 fps is 0.036 ms a frame (20 ticks spread over 100 frames)
        var summary = new ProfileSummary();
        summary.frame(new ProfileSummary.FrameSecond(100, 10, 12, 14, 4, 2));
        summary.timer("Clouds", 0.36, 0.06);
        summary.timer("- Field", 0.001, 0.18, true);

        var text = summary.text("weather");
        assertTrue(text.contains("Clouds 0.36/0.06 (9%/3%), Clouds field 0.00/0.04 (0%/2%)"), text);
    }

    @Test
    void aRecordingHasTheRandomBlockSamples() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Ticks as the random block effects would: 3 samples, a start and 4 particles 5 blocks out, 2 tail samples 40 out
        var counts = new int[RandomBlockSamples.SHELLS * RandomBlockSamples.KINDS];
        counts[5 * RandomBlockSamples.KINDS + RandomBlockSamples.SAMPLES] = 3;
        counts[5 * RandomBlockSamples.KINDS + RandomBlockSamples.STARTS] = 1;
        counts[5 * RandomBlockSamples.KINDS + RandomBlockSamples.PARTICLES] = 4;
        counts[40 * RandomBlockSamples.KINDS + RandomBlockSamples.TAIL] = 2;
        long sent = 0;
        while (recorder.isAlive()) {
            RandomBlockSamples.ticked(48, counts);
            sent++;
            Thread.sleep(50);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.RandomBlockSamples"))
                .toList();
        assertFalse(events.isEmpty());
        long ticks = 0;
        for (var event : events) {
            int shell = event.getInt("shell");
            assertTrue(shell == 5 || shell == 40, "shell " + shell);
            int eventTicks = event.getInt("ticks");
            assertEquals(48, event.getInt("range"));
            assertEquals(shell == 5 ? 3L * eventTicks : 0, event.getLong("samples"));
            assertEquals(shell == 5 ? eventTicks : 0, event.getLong("starts"));
            assertEquals(shell == 5 ? 4L * eventTicks : 0, event.getLong("particles"));
            assertEquals(shell == 40 ? 2L * eventTicks : 0, event.getLong("tailSamples"));
            assertEquals(0, event.getLong("effectBlocks"));
            assertEquals(0, event.getLong("sounds"));
            if (shell == 5)
                ticks += eventTicks;
        }
        // Some ticks fall before the recording starts, and are dropped; none after it are lost
        assertTrue(ticks > 0 && ticks <= sent, ticks + " of " + sent);
    }

    @Test
    void aRecordingHasTheAurora() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Drawn as the renderer would each frame: half strength, over a quarter of a 100x100 screen
        var aurora = Aurora.create(7, 3);
        while (recorder.isAlive()) {
            AuroraSamples.drawn(aurora, 0.5F, 2500.0, 10000);
            Thread.sleep(20);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Aurora"))
                .toList();
        assertFalse(events.isEmpty());
        for (var event : events) {
            assertTrue(event.getInt("frames") > 0);
            assertEquals(aurora.bands(), event.getInt("bands"));
            assertEquals(aurora.distance(), event.getFloat("distance"), 1e-6);
            assertEquals(aurora.height(), event.getFloat("height"), 1e-6);
            assertEquals(Math.toDegrees(aurora.heading()), event.getFloat("heading"), 1e-3);
            assertEquals(0.5F, event.getFloat("strength"), 1e-6);
            assertEquals(2500.0, event.getDouble("pixels"), 1e-6);
            assertEquals(0.25, event.getDouble("screenShare"), 1e-6);
        }
        // Not recording any more: nothing is kept for the next
        assertFalse(AuroraSamples.isRecording());
    }

    @Test
    void aRecordingHasTheRealisticAurora() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Drawn as the renderer would each frame: at Fast, to a 960x540 target, 0.6 of it above the horizon
        var aurora = RealisticAurora.create(11, 25);
        var moment = aurora.at(aurora.progressOf(RealisticAurora.Phase.EXPANSION));
        while (recorder.isAlive()) {
            RealisticAuroraSamples.drawn(aurora, moment, AuroraQuality.FAST, 0.75F, 960, 540, 0.6);
            Thread.sleep(20);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.RealisticAurora"))
                .toList();
        assertFalse(events.isEmpty());
        for (var event : events) {
            assertTrue(event.getInt("frames") > 0);
            assertEquals(aurora.activity().name(), event.getString("activity"));
            assertEquals(aurora.color().name(), event.getString("color"));
            assertEquals(moment.phase().name(), event.getString("phase"));
            assertEquals(Math.min(aurora.arcs().size(), RealisticAurora.MAX_ARCS), event.getInt("arcs"));
            assertEquals(moment.rayField() * moment.gain(), event.getFloat("rayField"), 1e-6);
            assertEquals("FAST", event.getString("quality"));
            assertEquals(AuroraQuality.FAST.fieldSamples(), event.getInt("fieldSamples"));
            assertEquals(960, event.getInt("width"));
            assertEquals(540, event.getInt("height"));
            assertEquals(0.75F, event.getFloat("strength"), 1e-6);
            assertEquals(0.6, event.getDouble("marchedShare"), 1e-9);
            assertEquals(0.6 * 960 * 540, event.getDouble("pixels"), 1e-6);
        }
        // Not recording any more: nothing is kept for the next
        assertFalse(RealisticAuroraSamples.isRecording());
    }

    // Stands in for one of the mod's particles: in the mod's package, so counted under its own name
    private static final class TestParticle {
    }

    @Test
    void particlesAreCountedByKindTheModsApartFromAllOthers() {
        ParticleSamples.take();
        ParticleSamples.tick();
        ParticleSamples.tick();
        ParticleSamples.frame();
        ParticleSamples.ticked(new TestParticle(), 1000);
        ParticleSamples.ticked(new TestParticle(), 3000);
        ParticleSamples.extracted(new TestParticle(), 500);
        ParticleSamples.ticked("a vanilla particle", 200);
        ParticleSamples.ticked(42, 100);

        var second = ParticleSamples.take();
        assertEquals(2, second.ticks());
        assertEquals(1, second.frames());
        var ours = second.types().stream().filter(t -> t.type().equals("ProfilingTests$TestParticle")).findFirst().orElseThrow();
        assertEquals(2, ours.ticked());
        assertEquals(4000, ours.tickNanos());
        assertEquals(1, ours.extracted());
        assertEquals(500, ours.extractNanos());
        var others = second.types().stream().filter(t -> t.type().equals(ParticleSamples.OTHERS)).findFirst().orElseThrow();
        assertEquals(2, others.ticked());
        assertEquals(300, others.tickNanos());
        assertEquals(2, second.types().size());
        // Taken: counted afresh
        assertTrue(ParticleSamples.take().types().isEmpty());
    }

    @Test
    void aSourcesWritesRunOneAtATime() throws InterruptedException {
        // JFR's periodic thread and the recording's own, as it ends, both run a sampled source's write
        var inside = new AtomicInteger();
        var most = new AtomicInteger();
        var source = ProfileRecording.Source.sampled(ParticlesEvent.class, () -> {
            most.accumulateAndGet(inside.incrementAndGet(), Math::max);
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            inside.decrementAndGet();
        }, () -> {
        }, () -> {
        });
        var write = Objects.requireNonNull(source.write());
        Runnable writes = () -> {
            for (int i = 0; i < 20; i++)
                write.run();
        };
        var a = new Thread(writes);
        var b = new Thread(writes);
        a.start();
        b.start();
        a.join();
        b.join();
        assertEquals(1, most.get());
    }

    @Test
    void aRecordingHasTheParticles() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // As the game would tick and draw them: three of ours a tick, 20 microseconds each
        while (recorder.isAlive()) {
            if (ParticleSamples.isRecording()) {
                ParticleSamples.tick();
                ParticleSamples.frame();
                for (int i = 0; i < 3; i++) {
                    ParticleSamples.ticked(new TestParticle(), 20_000);
                    ParticleSamples.extracted(new TestParticle(), 5_000);
                }
            }
            Thread.sleep(20);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Particles"))
                .toList();
        assertFalse(events.isEmpty());
        // The recording takes its second on a thread of its own, which can come between a tick and its particles, or
        // between a particle's count and its time: one second then has a particle or three fewer, and the next the
        // more (the recording's last a few fewer). The counting itself is exact (particlesAreCountedByKindTheModsApartFromAllOthers), so
        // only that the counts reach the events, each second's within a tick's particles.
        long ticks = 0, ticked = 0, frames = 0, extracted = 0;
        for (var event : events) {
            assertEquals("ProfilingTests$TestParticle", event.getString("type"));
            long eventTicked = event.getLong("ticked");
            long eventExtracted = event.getLong("extracted");
            assertEquals(3 * event.getLong("ticks"), eventTicked, 3);
            assertEquals(eventTicked * 20_000, event.getDuration("tickTime").toNanos(), 20_000);
            assertEquals(3 * event.getLong("frames"), eventExtracted, 3);
            assertEquals(eventExtracted * 5_000, event.getDuration("extractTime").toNanos(), 5_000);
            ticks += event.getLong("ticks");
            ticked += eventTicked;
            frames += event.getLong("frames");
            extracted += eventExtracted;
        }
        assertTrue(ticks > 0);
        assertEquals(3 * ticks, ticked, 3, "particles lost between seconds");
        assertEquals(3 * frames, extracted, 3, "particles lost between seconds");
        // Not recording any more
        assertFalse(ParticleSamples.isRecording());
    }

    @Test
    void aRecordingHasTheEnhancedSounds() throws Exception {
        var file = this.folder.resolve("test.jfr");
        // Counted before the recording: not in it
        SoundSamples.started(9_000_000);
        assertFalse(SoundSamples.isRecording());
        SoundSamples.setAvailable(true);
        try {
            var recorder = new Thread(() -> {
                try {
                    ProfileRecording.record(file, Duration.ofSeconds(2), environment());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            recorder.start();
            // A pass a tick, as the worker would
            while (recorder.isAlive()) {
                if (SoundSamples.isRecording())
                    soundPass();
                Thread.sleep(50);
            }
            recorder.join();
        } finally {
            SoundSamples.setAvailable(false);
        }

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.EnhancedSounds"))
                .toList();
        assertFalse(events.isEmpty());
        // A second can end partway through a pass, leaving its counts in two events: what they hold is checked in
        // enhancedSoundsEventsHoldWhatWasCounted
        int passes = 0;
        for (var event : events) {
            assertTrue(event.getBoolean("available"));
            assertTrue(event.getDouble("startPeak") <= 2.0, "peak " + event.getDouble("startPeak"));
            passes += event.getInt("passes");
        }
        assertTrue(passes > 0);
        assertFalse(SoundSamples.isRecording());
    }

    @Test
    void blockQueriesAreCountedOnlyWhileRecording() throws Exception {
        var file = this.folder.resolve("test.jfr");
        // Counted before the recording: not in it
        BlockQuerySamples.scanned(9_000_000, 1000);
        assertFalse(BlockQuerySamples.isRecording());
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // A scanner tick a tick, as the scanner would
        while (recorder.isAlive()) {
            if (BlockQuerySamples.isRecording())
                BlockQuerySamples.scanned(100_000, 1000);
            Thread.sleep(50);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.BlockQueries"))
                .toList();
        assertFalse(events.isEmpty());
        long blocks = 0, nanos = 0;
        for (var event : events) {
            blocks += event.getLong("scannerBlocks");
            nanos += event.getLong("scannerNanos");
        }
        assertTrue(blocks > 0);
        // Every tick counted was 100 ns a block: the one before the recording, 9000 ns a block, isn't there
        assertEquals(100.0, (double) nanos / blocks, 1e-9);
        assertFalse(BlockQuerySamples.isRecording());
    }

    @Test
    void aLookupIsTimedOnlyWhileRecording() {
        var lookup = BlockQuerySamples.BIOME;
        BlockQuerySamples.stop();
        lookup.take();
        // Not recording: no clock read, nothing counted
        long began = lookup.begin();
        assertEquals(0L, began);
        lookup.end(began);
        assertEquals(0L, lookup.take().units());

        BlockQuerySamples.start();
        try {
            began = lookup.begin();
            assertNotEquals(0L, began);
            lookup.end(began);
            var taken = lookup.take();
            assertEquals(1L, taken.batches());
            assertEquals(1L, taken.units());
            assertTrue(taken.nanos() >= 0L);
            // One begun before the recording started isn't counted when it ends
            lookup.end(0L);
            assertEquals(0L, lookup.take().units());
        } finally {
            BlockQuerySamples.stop();
        }
    }

    @Test
    void sectionBuildsAreCountedOnceAndOnlyWhileRecording() {
        SectionBuildSamples.stop();
        SectionBuildSamples.take();
        // Not recording: nothing counted, no clock read for the season work
        SectionBuildSamples.buildStarted();
        assertEquals(0L, SectionBuildSamples.workStarted());
        SectionBuildSamples.buildEnded();
        var taken = SectionBuildSamples.take();
        assertEquals(0L, taken.sections() + taken.sampledSections());

        SectionBuildSamples.start();
        try {
            // NeoForge's overload inside the vanilla one: one build
            SectionBuildSamples.buildStarted();
            SectionBuildSamples.buildStarted();
            SectionBuildSamples.buildEnded();
            SectionBuildSamples.buildEnded();
            taken = SectionBuildSamples.take();
            assertEquals(1L, taken.sections() + taken.sampledSections());

            // A stop part way through still ends the build it timed, and the next isn't counted
            SectionBuildSamples.buildStarted();
            SectionBuildSamples.stop();
            SectionBuildSamples.buildEnded();
            SectionBuildSamples.buildStarted();
            SectionBuildSamples.buildEnded();
            taken = SectionBuildSamples.take();
            assertEquals(1L, taken.sections() + taken.sampledSections());
        } finally {
            SectionBuildSamples.stop();
        }
    }

    @Test
    void seasonWorkIsTimedInOneSectionInEightAndOnlyInsideABuild() {
        SectionBuildSamples.start();
        try {
            SectionBuildSamples.take();
            // Outside a build (a particle's color, on this thread): not counted
            SectionBuildSamples.colorEnded(SectionBuildSamples.workStarted());
            assertEquals(0L, SectionBuildSamples.take().colorCalls());

            // Two whole rounds of sampling, wherever this thread's count stood: two sampled, in every build a color, a
            // leaf block's stage and its six faces' quad lists, counted only in the sampled two
            int builds = 2 * SectionBuildSamples.SAMPLE_EVERY;
            for (int i = 0; i < builds; i++) {
                SectionBuildSamples.buildStarted();
                SectionBuildSamples.colorEnded(SectionBuildSamples.workStarted());
                SectionBuildSamples.thinningEnded(SectionBuildSamples.workStarted());
                for (int face = 0; face < 6; face++)
                    SectionBuildSamples.thinningList();
                SectionBuildSamples.buildEnded();
            }
            // Outside a build, a list isn't counted either
            SectionBuildSamples.thinningList();
            var taken = SectionBuildSamples.take();
            assertEquals(2L, taken.sampledSections());
            assertEquals(builds - 2L, taken.sections());
            assertEquals(2L, taken.colorCalls());
            assertEquals(2L, taken.thinningBlocks());
            assertEquals(12L, taken.thinningLists());
            assertTrue(taken.colorNanos() >= 0L && taken.thinningNanos() >= 0L);
            assertTrue(taken.sampledBuildNanos() >= taken.colorNanos() + taken.thinningNanos());
        } finally {
            SectionBuildSamples.stop();
        }
    }

    @Test
    void sectionBuildEventsAreInTheRecording() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var recorder = new Thread(() -> {
            try {
                ProfileRecording.record(file, Duration.ofSeconds(2), environment());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        recorder.start();
        // Builds as the chunk builders would make them, a few a tick
        while (recorder.isAlive()) {
            for (int i = 0; i < 4; i++) {
                SectionBuildSamples.buildStarted();
                SectionBuildSamples.colorEnded(SectionBuildSamples.workStarted());
                SectionBuildSamples.buildEnded();
            }
            Thread.sleep(50);
        }
        recorder.join();

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.SectionBuilds"))
                .toList();
        assertFalse(events.isEmpty());
        long sections = 0, sampled = 0, colors = 0;
        for (var event : events) {
            sections += event.getInt("sections");
            sampled += event.getInt("sampledSections");
            colors += event.getLong("colorCalls");
        }
        assertTrue(sections > 0);
        assertTrue(sampled > 0);
        // One color a build, timed only in the sampled ones
        assertEquals(sampled, colors);
    }

    @Test
    void blockQueriesEventsHoldWhatWasCounted() throws Exception {
        var file = this.folder.resolve("test.jfr");
        try (var recording = new Recording()) {
            recording.enable(BlockQueriesEvent.class);
            recording.start();
            BlockQuerySamples.start();
            try {
                BlockQuerySamples.scanned(200_000, 2000);
                BlockQuerySamples.scanned(50_000, 0);
                BlockQuerySamples.traced(30_000, 12, 300);
                BlockQuerySamples.sampled(400_000, 1400);
                BlockQuerySamples.BIOME.add(60);
                BlockQuerySamples.BIOME.add(40);
                BlockQuerySamples.TEMPERATURE.add(90);
                BlockQuerySamples.PRECIPITATION.add(80);
                BlockQuerySamples.SEASON_TEMPERATURE.add(700);
                BlockQuerySamples.SEASON_PRECIPITATION.add(300);
                BlockQuerySamples.SEASON_PRECIPITATION.add(500);
                BlockQueriesEvent.write(BlockQuerySamples.take());
            } finally {
                BlockQuerySamples.stop();
            }
            recording.stop();
            recording.dump(file);
        }

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.BlockQueries"))
                .toList();
        assertEquals(1, events.size());
        var event = events.getFirst();
        // A tick that read no blocks isn't a scanner tick
        assertEquals(1, event.getInt("scannerTicks"));
        assertEquals(2000, event.getLong("scannerBlocks"));
        assertEquals(200_000, event.getLong("scannerNanos"));
        assertEquals(1, event.getInt("traceCalculations"));
        assertEquals(12, event.getLong("rays"));
        assertEquals(300, event.getLong("rayBlocks"));
        assertEquals(30_000, event.getLong("traceNanos"));
        assertEquals(1, event.getInt("randomTicks"));
        assertEquals(1400, event.getLong("randomSamples"));
        assertEquals(400_000, event.getLong("randomNanos"));
        assertEquals(2, event.getLong("biomeLookups"));
        assertEquals(100, event.getLong("biomeNanos"));
        assertEquals(1, event.getLong("temperatureLookups"));
        assertEquals(90, event.getLong("temperatureNanos"));
        assertEquals(1, event.getLong("precipitationLookups"));
        assertEquals(80, event.getLong("precipitationNanos"));
        assertEquals(1, event.getLong("seasonTemperatureLookups"));
        assertEquals(700, event.getLong("seasonTemperatureNanos"));
        assertEquals(2, event.getLong("seasonPrecipitationLookups"));
        assertEquals(800, event.getLong("seasonPrecipitationNanos"));
    }

    @Test
    void theSeasonProvidersQuestionsAreTimedWhateverTheProvider() {
        var oracle = Fakes.of(ILevelOracle.class, Map.of(
                "temperatureAt", _ -> 0.1F,
                "precipitationAt", _ -> Biome.Precipitation.SNOW));
        var seasons = new VanillaSeasons(oracle);
        var pos = new BlockPos(0, 64, 0);
        // Not recording: nothing counted
        seasons.getTemperatureAt(pos);
        BlockQuerySamples.start();
        try {
            seasons.getTemperatureAt(pos);
            // Through the provider's own helpers too, each one question
            assertTrue(seasons.isColdTemperature(pos));
            assertTrue(seasons.isSnowTemperature(pos));
            seasons.getPrecipitationAt(pos);
            var second = BlockQuerySamples.take();
            assertEquals(3, second.seasonTemperature().units());
            assertEquals(1, second.seasonPrecipitation().units());
        } finally {
            BlockQuerySamples.stop();
        }
    }

    @Test
    void theSummaryGivesAQuerysTimeAUnit() {
        var summary = new ProfileSummary();
        summary.query("scanner", "block", 2000, 200_000);
        summary.query("scanner", "block", 2000, 600_000);
        summary.query("rays", "block", 0, 0);
        summary.query("biome", "", 4, 240);
        var text = summary.text("general");
        // Added up over the seconds, then divided; a kind with nothing counted is left out
        assertTrue(text.contains("Queries (ns): scanner/block 200, biome 60"), text);
    }

    @Test
    void enhancedSoundsEventsHoldWhatWasCounted() throws Exception {
        var file = this.folder.resolve("test.jfr");
        try (var recording = new Recording()) {
            recording.enable(EnhancedSoundsEvent.class);
            recording.start();
            SoundSamples.start();
            try {
                soundPass();
                soundPass();
                EnhancedSoundsEvent.write(true, SoundSamples.take());
            } finally {
                SoundSamples.stop();
            }
            recording.stop();
            recording.dump(file);
        }

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.EnhancedSounds"))
                .toList();
        assertEquals(1, events.size());
        var event = events.getFirst();
        assertTrue(event.getBoolean("available"));
        assertEquals(2, event.getInt("passes"));
        assertEquals(2, event.getInt("starts"));
        assertEquals(2, event.getInt("deferred"));
        assertEquals(4, event.getInt("updates"));
        assertEquals(2, event.getInt("traced"));
        assertEquals(4, event.getInt("shared"));
        assertEquals(2, event.getInt("reused"));
        assertEquals(2, event.getInt("skipped"));
        assertEquals(4F, event.getFloat("sources"), 1e-6);
        assertEquals(4, event.getInt("sourcesPeak"));
        assertEquals(2.0, event.getDouble("startMean"), 1e-9);
        assertEquals(2.0, event.getDouble("startPeak"), 1e-9);
        assertEquals(2.0, event.getDouble("updateMean"), 1e-9);
        assertEquals(3.0, event.getDouble("updatePeak"), 1e-9);
        assertEquals(5.0, event.getDouble("passMean"), 1e-9);
        assertEquals(1.5, event.getDouble("traceMean"), 1e-9);
        assertEquals(1.5, event.getDouble("tracePeak"), 1e-9);
    }

    // 4 sounds, one starting (2 ms) and two updates (1 and 3 ms); of their calculations one traced (1.5 ms), two shared,
    // one reused its own and one was skipped
    private static void soundPass() {
        SoundSamples.started(2_000_000);
        SoundSamples.deferred();
        SoundSamples.updated(1_000_000);
        SoundSamples.updated(3_000_000);
        SoundSamples.traced(1_500_000);
        SoundSamples.shared();
        SoundSamples.shared();
        SoundSamples.reused();
        SoundSamples.skipped();
        SoundSamples.pass(5_000_000, 4);
    }

    @Test
    void randomBlockSamplesGoInTheirShell() {
        var center = new BlockPos(100, 64, -200);
        assertEquals(RandomBlockSamples.STARTS, RandomBlockSamples.index(center, center, RandomBlockSamples.STARTS));
        // 3, 4, 0 is 5 blocks out; 3, 4, 1 is a little more, still in shell 5
        assertEquals(5 * RandomBlockSamples.KINDS + RandomBlockSamples.SOUNDS,
                RandomBlockSamples.index(center.offset(3, 4, 0), center, RandomBlockSamples.SOUNDS));
        assertEquals(5 * RandomBlockSamples.KINDS, RandomBlockSamples.index(center.offset(-3, 4, 1), center, 0));
        // Past the last shell counts in the last
        assertEquals((RandomBlockSamples.SHELLS - 1) * RandomBlockSamples.KINDS + RandomBlockSamples.TAIL,
                RandomBlockSamples.index(center.offset(200, 0, 0), center, RandomBlockSamples.TAIL));
    }

    @Test
    void aRecordingHasTheFeatures() throws Exception {
        var file = this.folder.resolve("test.jfr");
        var environment = environment();
        ProfileRecording.record(file, Duration.ofSeconds(1), environment);

        var events = RecordingFile.readAllEvents(file).stream()
                .filter(e -> e.getEventType().getName().equals("dsurround.Feature"))
                .map(e -> new ProfileFeature(e.getString("kind"), e.getString("name"), e.getString("state"), e.getBoolean("usual")))
                .toList();
        // Written together, so they can share a timestamp, and JFR hands those back in any order
        assertEquals(environment.features().size(), events.size());
        assertEquals(new HashSet<>(environment.features()), new HashSet<>(events));
    }

    @Test
    void theEnvironmentNamesNoOne() {
        // Of the system, only Java's and the operating system's versions: nothing of the account, its folders or the
        // machine's name
        var system = ProfileEnvironment.javaRuntime() + " " + ProfileEnvironment.operatingSystem();
        var personal = Stream.of(System.getProperty("user.name"), System.getProperty("user.home"), System.getenv("COMPUTERNAME"),
                        System.getenv("HOSTNAME"), System.getenv("USERNAME"))
                .filter(Objects::nonNull).filter(s -> s.length() >= 3).toList();
        for (var text : personal)
            assertFalse(system.contains(text), "the environment holds \"" + text + "\"");
    }

    @Test
    void everyEventOfTheModIsASource() throws IOException {
        // An event class left out of the table would never be registered, enabled or written, and its sampler never
        // started: each is a row, once
        var types = ProfileRecording.sources().stream().map(source -> source.type().getSimpleName() + ".java").toList();
        assertEquals(types.size(), new HashSet<>(types).size(), "a type is in the table twice: " + types);
        try (Stream<Path> files = Files.list(Path.of("src/main/java/org/orecruncher/dsurround/profiling"))) {
            var events = files.map(p -> p.getFileName().toString()).filter(name -> name.endsWith("Event.java")).sorted().toList();
            assertEquals(events, types.stream().sorted().toList());
        }
    }

    @Test
    void onlyTheRecordingUsesJfr() throws IOException {
        // Anywhere else, a class using jdk.jfr would fail to load in a Java without that module, and could take the
        // game down with it
        var sources = Path.of("src/main/java");
        try (Stream<Path> files = Files.walk(sources)) {
            var users = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return Files.readString(p).contains("import jdk.jfr");
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
            assertEquals(List.of("AuroraEvent.java", "BlockQueriesEvent.java", "EnhancedSoundsEvent.java", "EnvironmentEvent.java", "FeatureEvent.java", "FramesEvent.java", "HandlerTickEvent.java", "ModEvent.java", "ParticlesEvent.java", "ProfileRecording.java", "ProfileSummary.java", "RandomBlockSamplesEvent.java", "RealisticAuroraEvent.java", "RenderTimerEvent.java", "SectionBuildsEvent.java"), users);
        }
    }
}
