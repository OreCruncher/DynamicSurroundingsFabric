// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.bench;

import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

public class ScenarioTests {

    private static Scenario parse(String json) {
        return Scenario.parse("test", JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void readsTheSampleScenario() throws Exception {
        // The sample in scripts/bench, from common/ where the tests run
        var scenario = Scenario.read(Path.of("../scripts/bench/dust-low.json"));
        assertEquals("dust-low", scenario.name());
        assertEquals("bench", scenario.world());
        assertEquals(20261208L, scenario.seed().orElseThrow());
        assertEquals("minecraft:desert", scenario.scenes().get("dust").biome());
        assertEquals("weather", scenario.scenes().get("dust").profile());
        assertEquals(List.of("default", "low"), scenario.runs().stream().map(Scenario.Run::label).toList());
        assertEquals(4, scenario.runs().get(1).settings().size());
        assertEquals("PUFFS", scenario.runs().get(1).settings().get("weatherOptions.precipitation.dustStyle").getAsString());
        assertEquals(1920, scenario.width().orElseThrow());
        assertEquals(1080, scenario.height().orElseThrow());
    }

    @Test
    void runsUseSettingSetsThenTheirOwn() {
        var scenario = parse("""
                {"settingSets": {"off": {"a.x": false, "a.y": false}, "far": {"b.range": 64}},
                 "scenes": {"s": {}},
                 "runs": [{"label": "one", "scene": "s", "use": "off", "settings": {"a.y": true}},
                          {"label": "two", "scene": "s", "use": ["off", "far"]}]}""");
        var one = scenario.runs().get(0).settings();
        assertFalse(one.get("a.x").getAsBoolean());
        assertTrue(one.get("a.y").getAsBoolean());
        assertEquals(64, scenario.runs().get(1).settings().get("b.range").getAsInt());
        assertEquals(3, scenario.runs().get(1).settings().size());
        assertThrows(IllegalArgumentException.class, () -> parse(
                "{\"scenes\": {\"s\": {}}, \"runs\": [{\"scene\": \"s\", \"use\": \"missing\"}]}"));
    }

    @Test
    void aSceneMayArriveToOneSideOfItsPlace() {
        var scenario = parse("""
                {"scenes": {"raised": {"offset": [160, -40]}, "plain": {}},
                 "runs": [{"scene": "raised"}]}""");
        assertEquals(160, scenario.scenes().get("raised").offsetX());
        assertEquals(-40, scenario.scenes().get("raised").offsetZ());
        assertEquals(0, scenario.scenes().get("plain").offsetX());
        assertEquals(0, scenario.scenes().get("plain").offsetZ());
    }

    @Test
    void everyScenarioReads() throws Exception {
        // A scenario that doesn't read fails only once a bench run reaches it, in the middle of a chain
        try (var files = Files.list(Path.of("../scripts/bench"))) {
            var names = files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).toList();
            assertFalse(names.isEmpty());
            for (var name : names)
                assertDoesNotThrow(() -> Scenario.read(Path.of("../scripts/bench/" + name)), name);
        }
    }

    @Test
    void movedScenariosHaveNoSidewaysTeleport() throws Exception {
        // A sideways tp in the commands lands the stage's fills where nothing is loaded yet: they fail, and the player
        // falls to the ground. Raised stages stand aside with "offset" instead (README.md, "Raised stages")
        for (var name : List.of("dust-devils", "snowspouts", "firespouts", "boats", "shore", "wisps")) {
            var scenario = Scenario.read(Path.of("../scripts/bench/" + name + ".json"));
            for (var entry : scenario.scenes().entrySet()) {
                var scene = entry.getValue();
                assertTrue(scene.offsetX() != 0 || scene.offsetZ() != 0, name + ": " + entry.getKey() + " stands on its place");
                for (var command : scene.commands())
                    assertFalse(command.matches("tp @s ~-?\\d+ .*"), name + ": " + command);
            }
        }
    }

    @Test
    void scenesMayRunCommandsOnceSettled() {
        var scenario = parse("""
                {"scenes": {"stage": {"commands": ["fill"], "settledCommands": ["fill again"]}, "plain": {}},
                 "runs": [{"scene": "stage"}]}""");
        assertEquals(List.of("fill again"), scenario.scenes().get("stage").settledCommands());
        assertEquals(List.of(), scenario.scenes().get("plain").settledCommands());
    }

    @Test
    void scenesMayRunCommandsPartWayThroughTheRecording() {
        var scenario = parse("""
                {"scenes": {"turn": {"recordCommands": [{"at": 20, "commands": ["dsseason early_winter"]},
                                                        {"at": 5, "commands": ["dsseason late_autumn", "say hi"]}]},
                            "plain": {}},
                 "runs": [{"scene": "turn"}]}""");
        var timed = scenario.scenes().get("turn").recordCommands();
        // In the order they run, whatever the file's
        assertEquals(List.of(5D, 20D), timed.stream().map(Scenario.Timed::seconds).toList());
        assertEquals(List.of("dsseason late_autumn", "say hi"), timed.getFirst().commands());
        assertEquals(List.of(), scenario.scenes().get("plain").recordCommands());
    }

    @Test
    void aRunMayHaveAWindowSizeOfItsOwn() {
        var scenario = parse("""
                {"video": {"width": 1920, "height": 1080}, "scenes": {"desert": {}},
                 "runs": [{"label": "4k", "scene": "desert", "video": {"width": 3840, "height": 2160}},
                          {"label": "1080p", "scene": "desert"}]}""");
        assertEquals(OptionalInt.of(3840), scenario.runs().get(0).width());
        assertEquals(OptionalInt.of(2160), scenario.runs().get(0).height());
        // The scenario's, then
        assertTrue(scenario.runs().get(1).width().isEmpty());
    }

    @Test
    void aRenderDistanceForTheScenarioOrARun() {
        var scenario = parse("""
                {"video": {"renderDistance": 16}, "scenes": {"forest": {}},
                 "runs": [{"label": "far", "scene": "forest", "video": {"renderDistance": 32}},
                          {"label": "usual", "scene": "forest"}]}""");
        assertEquals(OptionalInt.of(16), scenario.renderDistance());
        assertEquals(OptionalInt.of(32), scenario.runs().get(0).renderDistance());
        assertTrue(scenario.runs().get(1).renderDistance().isEmpty());
    }

    @Test
    void aLeakCheckNeedsNoRunsAndHasDefaults() {
        var scenario = Scenario.parse("leaks", JsonParser.parseString("""
                {"scenes": {}, "leakCheck": {}}
                """).getAsJsonObject());
        assertTrue(scenario.runs().isEmpty());
        var spec = scenario.leakCheck();
        assertNotNull(spec);
        assertEquals(List.of("minecraft:the_nether", "minecraft:the_end"), spec.dimensions());
        assertEquals(2, spec.cycles());
        assertEquals(10, spec.stay());
        assertTrue(spec.heapDump());
        assertThrows(IllegalArgumentException.class, () -> Scenario.parse("leaks", JsonParser.parseString("""
                {"leakCheck": {"dimensions": ["minecraft:overworld"]}}
                """).getAsJsonObject()), "the overworld is where each trip starts and ends");
    }

    @Test
    void readsTheLeakCheckScenario() throws Exception {
        var scenario = Scenario.read(Path.of("../scripts/bench/leak-check.json"));
        assertNotNull(scenario.leakCheck());
        assertNull(Scenario.read(Path.of("../scripts/bench/dust-low.json")).leakCheck());
    }

    @Test
    void aSceneMayBeInAnotherDimension() {
        var scenario = parse("""
                {"scenes": {"lava": {"biome": "minecraft:basalt_deltas", "dimension": "minecraft:the_nether"}, "plain": {}},
                 "runs": [{"scene": "lava"}]}""");
        assertEquals("minecraft:the_nether", scenario.scenes().get("lava").dimension());
        // The Overworld, then
        assertNull(scenario.scenes().get("plain").dimension());
    }

    @Test
    void scenesMayRunCommandsBeforeTheScreenshot() {
        var scenario = parse("""
                {"scenes": {"storm": {"shotCommands": ["dsweather lightning"], "shotDelay": 8}, "plain": {}},
                 "runs": [{"scene": "storm"}]}""");
        assertEquals(List.of("dsweather lightning"), scenario.scenes().get("storm").shotCommands());
        assertEquals(8, scenario.scenes().get("storm").shotDelay());
        assertEquals(List.of(), scenario.scenes().get("plain").shotCommands());
        assertEquals(0, scenario.scenes().get("plain").shotDelay());
    }

    @Test
    void scenesMayPlaySounds() {
        var scenario = parse("""
                {"volume": 0.05,
                 "scenes": {"box": {"sounds": [
                     {"id": "minecraft:block.stone_button.click_on", "perSecond": 20, "minRadius": 1.5, "radius": 5, "seed": 7},
                     {"id": "minecraft:block.beacon.ambient", "count": 8}]}, "plain": {}},
                 "runs": [{"scene": "box"}]}""");
        assertEquals(0.05, scenario.volume().orElseThrow(), 1e-9);
        var sounds = scenario.scenes().get("box").sounds();
        assertEquals(new Scenario.Sounds("minecraft:block.stone_button.click_on", 20, 0, 1.5, 5, 1, 1, 7), sounds.get(0));
        // Left out: no rate, from the player out to 8 blocks, full volume and pitch, seed 1
        assertEquals(new Scenario.Sounds("minecraft:block.beacon.ambient", 0, 8, 0, 8, 1, 1, 1), sounds.get(1));
        assertEquals(List.of(), scenario.scenes().get("plain").sounds());
        assertTrue(parse("{\"scenes\": {\"s\": {}}, \"runs\": [{\"scene\": \"s\"}]}").volume().isEmpty());
    }

    @Test
    void aSoundNeedsAnIdARateOrCountAndAShell() {
        for (var sound : List.of("{\"perSecond\": 1}", "{\"id\": \"a:b\"}", "{\"id\": \"a:b\", \"count\": 1, \"minRadius\": 9, \"radius\": 4}"))
            assertThrows(IllegalArgumentException.class, () -> parse(
                    "{\"scenes\": {\"s\": {\"sounds\": [" + sound + "]}}, \"runs\": [{\"scene\": \"s\"}]}"), sound);
    }

    @Test
    void readsTheSoundScenario() throws Exception {
        var scenario = Scenario.read(Path.of("../scripts/bench/sound.json"));
        assertTrue(scenario.volume().orElseThrow() > 0);
        for (var scene : scenario.scenes().values())
            assertFalse(scene.sounds().isEmpty());
        // Each run of a scene hears the same sounds: the occluded scene's from the same seeds as the box's
        var enclosed = scenario.scenes().get("sound-enclosed").sounds();
        var occluded = scenario.scenes().get("sound-occluded").sounds();
        for (int i = 0; i < enclosed.size(); i++)
            assertEquals(enclosed.get(i).seed(), occluded.get(i).seed());
    }

    @Test
    void aCommandThatHadNothingToChangeHasntFailed() {
        // A scene's fill on its next run finds the scene built; sendFailure wraps the message in a styled one
        var nothing = Component.translatable("commands.fill.failed");
        assertTrue(ScenarioRunner.nothingToChange(List.of(nothing)));
        assertTrue(ScenarioRunner.nothingToChange(List.of(Component.translatable("argument.entity.notfound.entity"))));
        assertTrue(ScenarioRunner.nothingToChange(List.of(Component.empty().append(nothing).withStyle(ChatFormatting.RED))));
        assertTrue(ScenarioRunner.nothingToChange(List.of(Component.translatable("commands.setblock.failed"))));
        // A setup's gamerule or time already at its value
        assertTrue(ScenarioRunner.nothingToChange(List.of(Component.translatable("commands.gamerule.not_set"))));
        assertTrue(ScenarioRunner.nothingToChange(List.of(Component.translatable("commands.time.set.already_at_time"))));
        // A fill above the build limit, or nothing said at all, has failed
        assertFalse(ScenarioRunner.nothingToChange(List.of(Component.translatable("argument.pos.outofworld"))));
        assertFalse(ScenarioRunner.nothingToChange(List.of()));
        assertFalse(ScenarioRunner.nothingToChange(List.of(nothing, Component.literal("Unknown block type"))));
    }

    @Test
    void theNothingToChangeMessagesAreTheGames() {
        // A key the game renames would quietly stop matching, and the failures would come back
        var language = Language.getInstance();
        for (var key : ScenarioRunner.NOTHING_TO_CHANGE)
            assertTrue(language.has(key), key);
    }

    @Test
    void repeatsAlternateTheOrder() {
        var scenario = parse("""
                {"repeats": 3, "scenes": {"s": {}},
                 "runs": [{"label": "a", "scene": "s"}, {"label": "b", "scene": "s"}]}""");
        assertEquals(List.of("a", "b", "b", "a", "a", "b"), scenario.order().stream().map(Scenario.Run::label).toList());
    }

    @Test
    void aRunMadeOnceComesFirstAndIsNotRepeated() {
        // Wherever it is in the list: the session's first run reads high, so it goes ahead of every measured one
        var scenario = parse("""
                {"repeats": 2, "scenes": {"s": {}},
                 "runs": [{"label": "a", "scene": "s"}, {"label": "prime", "scene": "s", "once": true},
                          {"label": "b", "scene": "s"}]}""");
        assertEquals(List.of("prime", "a", "b", "b", "a"), scenario.order().stream().map(Scenario.Run::label).toList());
    }

    @Test
    void defaultsFillWhatIsLeftOut() {
        var scenario = parse("{\"scenes\": {\"s\": {}}, \"runs\": [{\"scene\": \"s\"}]}");
        assertEquals("bench", scenario.world());
        assertTrue(scenario.seed().isEmpty());
        assertEquals(1, scenario.repeats());
        assertTrue(scenario.screenshot());
        assertNull(scenario.vsync());
        assertEquals("general", scenario.scenes().get("s").profile());
        assertEquals("s-0", scenario.runs().getFirst().label());
    }

    @Test
    void aRunMustNameAScene() {
        assertThrows(IllegalArgumentException.class, () -> parse("{\"scenes\": {}, \"runs\": [{\"scene\": \"nowhere\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{\"scenes\": {\"s\": {}}, \"runs\": []}"));
    }
}
