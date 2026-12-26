// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixinutils;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStreamReader;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class OptionalHookTests {

    private static final String TARGET = "net/minecraft/client/renderer/LevelRenderer";

    // A class with a method calling the named methods of the class
    private static ClassNode classCalling(String... names) {
        var node = new ClassNode();
        node.name = TARGET;
        var method = new MethodNode(Opcodes.ACC_PUBLIC, "renderLevel", "()V", null, null);
        for (var name : names)
            method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, TARGET, name, "()V", false));
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(method);
        return node;
    }

    @Test
    void aHandlerRenamedByMixinIsFound() {
        assertTrue(OptionalHook.calls(classCalling("modifyExpressionValue$zza000$dsurround$tintSkyColor"), "dsurround$tintSkyColor"));
        assertTrue(OptionalHook.calls(classCalling("dsurround$tintSkyColor"), "dsurround$tintSkyColor"));
    }

    @Test
    void aHandlerNotCalledIsMissing() {
        assertFalse(OptionalHook.calls(classCalling("renderSky"), "dsurround$tintSkyColor"));
        // Only the end of the name counts: another handler sharing the start of it isn't this one
        assertFalse(OptionalHook.calls(classCalling("handler$zza000$dsurround$stormRainLevel"), "dsurround$stormRainLevelDrawn"));
    }

    @Test
    void aHandlerWithSugarIsCalledThroughItsBridge() {
        // The game's code calls MixinExtras' bridge, which calls the handler
        var node = classCalling("wrapOperation$zhh000$dsurround$afterSectionLayer$mixinextras$bridge$139");
        assertTrue(OptionalHook.calls(node, "dsurround$afterSectionLayer"));
    }

    @Test
    void theBridgeCallingTheHandlerDoesntCount() {
        // MixinExtras makes the bridge even when the injection found nowhere to go
        var node = classCalling("renderSectionLayer");
        var bridge = new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$zhh000$dsurround$afterSectionLayer$mixinextras$bridge$139", "()V", null, null);
        bridge.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, TARGET, "wrapOperation$zhh000$dsurround$afterSectionLayer", "()V", false));
        bridge.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(bridge);
        assertFalse(OptionalHook.calls(node, "dsurround$afterSectionLayer"));
    }

    @Test
    void aHandlerInCodeAnotherModsWrapMethodMovedIsFound() {
        // Another mod's @WrapMethod moves the method's code, our injection in it, to a method of MixinExtras' that its
        // wrapper calls (Iris's around WeatherEffectRenderer.render, in the Fresh & Smooth pack)
        var node = classCalling("wrapMethod$fcg000$iris$disableWeather");
        var wrapped = new MethodNode(Opcodes.ACC_PRIVATE, "render$mixinextras$wrapped$55", "()V", null, null);
        wrapped.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, TARGET, "handler$zpf000$dsurround$renderPrecipitation", "()V", false));
        wrapped.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(wrapped);
        assertTrue(OptionalHook.calls(node, "dsurround$renderPrecipitation"));
    }

    @Test
    void callsToAnotherClassDontCount() {
        var node = classCalling();
        node.methods.getFirst().instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, "other/Owner", "dsurround$tintSkyColor", "()V", false));
        assertFalse(OptionalHook.calls(node, "dsurround$tintSkyColor"));
    }

    @Test
    void aHookIsMissingIfAnyOfItsHandlersIs() {
        var particleEngine = classCalling("handler$zzb000$dsurround$markWindBlown");
        var particle = classCalling("localvar$zzc000$dsurround$driftX");
        var targets = Map.of(
                "org.orecruncher.dsurround.mixins.core.MixinParticleEngine", particleEngine,
                "org.orecruncher.dsurround.mixins.core.MixinParticle", particle);
        assertEquals(OptionalHook.Status.MISSING, OptionalHook.statusOf(OptionalHook.WIND_BLOWN_PARTICLES, targets::get));
    }

    @Test
    void aHookWithAllItsHandlersCalledApplied() {
        var particleEngine = classCalling("handler$zzb000$dsurround$markWindBlown");
        var particle = classCalling("localvar$zzc000$dsurround$driftX", "localvar$zzc001$dsurround$driftZ");
        var targets = Map.of(
                "org.orecruncher.dsurround.mixins.core.MixinParticleEngine", particleEngine,
                "org.orecruncher.dsurround.mixins.core.MixinParticle", particle);
        assertEquals(OptionalHook.Status.APPLIED, OptionalHook.statusOf(OptionalHook.WIND_BLOWN_PARTICLES, targets::get));
    }

    @Test
    void aHookWhoseClassWasntSeenIsUnknown() {
        assertEquals(OptionalHook.Status.UNKNOWN, OptionalHook.statusOf(OptionalHook.SKY_TINT, name -> null));
    }

    @Test
    void everyHandlerIsAnOptionalInjectorInItsMixin() throws Exception {
        // A handler renamed or moved would quietly be reported missing; a required one would never be
        for (var hook : OptionalHook.values()) {
            for (var site : hook.sites()) {
                var mixin = Class.forName(site.mixinClassName(), false, getClass().getClassLoader());
                for (var name : site.handlers()) {
                    var handler = Arrays.stream(mixin.getDeclaredMethods())
                            .filter(m -> m.getName().equals(name))
                            .findFirst();
                    assertTrue(handler.isPresent(), () -> site + ": " + name);
                    assertEquals(0, require(handler.get()), () -> site + ": " + name);
                }
            }
        }
    }

    // Optional injections that aren't hooks, and why: what they do isn't a feature of the game's code to report
    private static final Map<String, String> NOT_HOOKS = Map.of(
            "core.MixinClothCategoryLabelWidget.dsurround$clickNameText",
            "Cloth Config's own screen (a click on a section's name opens it), not the game's code",
            "core.MixinSectionCompiler.dsurround$timedNeoForge",
            "NeoForge's overload only, not there on Fabric; it feeds a recording, which then shows no builds, and lets go of the thinning's region (else held until the thread's next build)",
            "core.MixinSectionCompiler.dsurround$blocksMeshed",
            "NeoForge's additional section renderers only, not there on Fabric; missing, their geometry may take the last block's thinning");

    @Test
    void everyOptionalInjectionIsAHook() throws Exception {
        // The other way round: an injection made optional (require = 0) but left out of the list was never checked or
        // reported, and its feature could be lost unseen (1.12.2's dsurround_beforeWorldPass was)
        var listed = new HashSet<String>();
        for (var hook : OptionalHook.values())
            for (var site : hook.sites())
                for (var name : site.handlers())
                    listed.add(site.mixin() + "." + name);
        var unlisted = new ArrayList<String>();
        for (var mixin : mixins())
            for (var method : classNode(mixin).methods)
                if (isOptional(method)) {
                    var name = mixin + "." + method.name;
                    if (!listed.contains(name) && !NOT_HOOKS.containsKey(name))
                        unlisted.add(name);
                }
        assertTrue(unlisted.isEmpty(), () -> "optional (require = 0) but not in OptionalHook: " + unlisted);
        for (var name : NOT_HOOKS.keySet())
            assertFalse(listed.contains(name), () -> name + " is a hook now: take it out of NOT_HOOKS");
    }

    @Test
    void theOptionalInjectionsAreFound() throws Exception {
        // The scan above sees what it looks for: every listed handler, and those set aside
        var optional = new HashSet<String>();
        for (var mixin : mixins())
            for (var method : classNode(mixin).methods)
                if (isOptional(method))
                    optional.add(mixin + "." + method.name);
        for (var hook : OptionalHook.values())
            for (var site : hook.sites())
                for (var name : site.handlers())
                    assertTrue(optional.contains(site.mixin() + "." + name), () -> site + ": " + name);
        assertTrue(optional.containsAll(NOT_HOOKS.keySet()), () -> "not found: " + NOT_HOOKS.keySet());
    }

    // The mixins of the config, after its package
    private static List<String> mixins() throws Exception {
        try (var stream = OptionalHookTests.class.getResourceAsStream("/dsurround.mixins.json")) {
            assertNotNull(stream);
            var config = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var names = new ArrayList<String>();
            for (var key : List.of("mixins", "client", "server"))
                if (config.has(key))
                    config.getAsJsonArray(key).forEach(e -> names.add(e.getAsString()));
            assertFalse(names.isEmpty());
            return names;
        }
    }

    // Read, not loaded: loading would resolve the classes of other mods a mixin names (Cloth Config's)
    private static ClassNode classNode(String mixin) throws Exception {
        var path = "/org/orecruncher/dsurround/mixins/" + mixin.replace('.', '/') + ".class";
        try (var stream = OptionalHookTests.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            var node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_CODE);
            return node;
        }
    }

    // Whether an injector annotation on the method has require = 0
    private static boolean isOptional(MethodNode method) {
        var all = new ArrayList<AnnotationNode>();
        if (method.visibleAnnotations != null)
            all.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null)
            all.addAll(method.invisibleAnnotations);
        for (var annotation : all)
            if (annotation.values != null)
                for (int i = 0; i + 1 < annotation.values.size(); i += 2)
                    if ("require".equals(annotation.values.get(i)) && Integer.valueOf(0).equals(annotation.values.get(i + 1)))
                        return true;
        return false;
    }

    // The require of the method's injector annotation
    private static int require(Method method) throws Exception {
        for (Annotation annotation : method.getDeclaredAnnotations()) {
            try {
                return (int) annotation.annotationType().getMethod("require").invoke(annotation);
            } catch (NoSuchMethodException ignored) {
                // Not an injector
            }
        }
        throw new AssertionError("No injector annotation on " + method);
    }

    @Test
    void everyHookAndItsDsconflictsMessageIsTranslated() throws Exception {
        try (var stream = OptionalHookTests.class.getResourceAsStream("/assets/dsurround/lang/en_us.json")) {
            assertNotNull(stream);
            var lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var hook : OptionalHook.values())
                assertTrue(lang.has(hook.translationKey()), hook::name);
            assertTrue(lang.has("dsurround.command.dsconflicts.hook"));
        }
    }

    @Test
    void nothingIsReportedBeforeTheCheck() {
        for (var hook : OptionalHook.values()) {
            assertEquals(OptionalHook.Status.UNKNOWN, hook.status(), hook::name);
            assertTrue(hook.describe().isEmpty(), hook::name);
        }
    }
}
