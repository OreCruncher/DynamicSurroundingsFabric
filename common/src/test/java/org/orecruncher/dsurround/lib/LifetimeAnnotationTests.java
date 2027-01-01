// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.lib.di.Injection;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every long-lived collection field says how long what it holds lives ({@link Lifetime}): each static one, and each
 * of a class the game keeps one of: the handlers, and what the container makes as a singleton (the class constants
 * handed to {@code registerSingleton} and {@code resolve}, and what their constructors and {@link Injection} fields
 * ask for in turn). Read from the compiled classes, without loading them. The development bench, left out of the
 * published jars, isn't held to it.
 */
class LifetimeAnnotationTests {

    private static final String ROOT = "org/orecruncher/dsurround/";
    private static final String ANNOTATION = Type.getDescriptor(Lifetime.class);
    private static final String INJECTION = Type.getDescriptor(Injection.class);
    private static final String HANDLER_BASE = ROOT + "processing/AbstractClientHandler";
    private static final Set<String> CONTAINER_CALLS = Set.of("resolve", "registerSingleton");
    private static final Set<String> CONTAINERS = Set.of(ROOT + "lib/di/ContainerManager", ROOT + "lib/di/IServiceContainer",
            ROOT + "lib/di/internal/DependencyContainer");
    // A collection by its declared type: java.util's and its concurrent ones, fastutil's, Guava's mutable ones, and
    // our own
    private static final Pattern COLLECTION = Pattern.compile("L(java/util/([\\w$]+/)*[\\w$]*(Map|List|Set|Collection|Deque|Queue)"
            + "|it/unimi/dsi/fastutil/.*|com/google/common/collect/(?!Immutable).*|" + ROOT + "lib/collections/(?!Pair).*);");

    @Test
    void everyLongLivedCollectionSaysItsLifetime() throws Exception {
        var classes = classes();
        var kept = keptOne(classes);
        var missing = new TreeSet<String>();
        var unexplained = new ArrayList<String>();
        for (var c : classes.values()) {
            if (c.name.startsWith(ROOT + "bench/"))
                continue;
            boolean one = kept.contains(c.name);
            for (var f : c.fields) {
                if ((f.access & Opcodes.ACC_SYNTHETIC) != 0 || !COLLECTION.matcher(f.desc).matches())
                    continue;
                if ((f.access & Opcodes.ACC_STATIC) == 0 && !one)
                    continue;
                var where = c.name.substring(ROOT.length()).replace('/', '.') + "." + f.name;
                var lifetime = lifetimeOf(f);
                if (lifetime == null) {
                    missing.add(where);
                    continue;
                }
                var note = value(lifetime, "note");
                if ("BOUNDED".equals(value(lifetime, "value")) && (note == null || note.isBlank()))
                    unexplained.add(where + " (BOUNDED: say how)");
            }
        }
        assertTrue(missing.isEmpty(), "long-lived collections without @Lifetime (" + missing.size() + "):\n  "
                + String.join("\n  ", missing));
        assertTrue(unexplained.isEmpty(), String.join("\n", unexplained));
    }

    @Test
    void theClassesKeptOneOfAreFound() throws Exception {
        var kept = keptOne(classes());
        // A handler, a registered implementation, one resolved by class, and one only a constructor asks for
        for (var name : List.of("processing/CloudHandler", "runtime/oracle/impl/LevelOracle", "processing/Handlers",
                "config/libraries/impl/BlockLibrary"))
            assertTrue(kept.contains(ROOT + name), name);
        assertFalse(kept.contains(ROOT + "lib/Lifetimes"), "static only: no instance kept");
    }

    @Test
    void anUnmarkedStaticMapIsFound() {
        var f = new FieldNode(Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE, "CACHE", "Ljava/util/Map;", null, null);
        assertTrue(COLLECTION.matcher(f.desc).matches());
        assertNull(lifetimeOf(f));
        assertTrue(COLLECTION.matcher("Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;").matches());
        assertTrue(COLLECTION.matcher("Ljava/util/concurrent/ConcurrentHashMap;").matches());
        assertTrue(COLLECTION.matcher("L" + ROOT + "lib/collections/ObjectArray;").matches());
        assertFalse(COLLECTION.matcher("Lcom/google/common/collect/ImmutableList;").matches(), "immutable: nothing grows");
        assertFalse(COLLECTION.matcher("Ljava/lang/String;").matches());
    }

    /**
     * The classes the game keeps one instance of: the handlers, and the container's singletons
     */
    private static Set<String> keptOne(Map<String, ClassNode> classes) {
        var kept = new TreeSet<String>();
        var queue = new ArrayDeque<String>();
        for (var c : classes.values()) {
            if (isHandler(c, classes))
                queue.add(c.name);
            for (var m : c.methods)
                if (callsContainer(m))
                    for (var insn : m.instructions)
                        if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t && t.getSort() == Type.OBJECT)
                            queue.add(t.getInternalName());
        }
        while (!queue.isEmpty()) {
            var c = classes.get(queue.poll());
            if (c == null || (c.access & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT)) != 0 || !kept.add(c.name))
                continue;
            // What it is made with is resolved from the container too: one of each
            for (var m : c.methods)
                if (m.name.equals("<init>"))
                    for (var t : Type.getArgumentTypes(m.desc))
                        if (t.getSort() == Type.OBJECT)
                            queue.add(t.getInternalName());
            for (var f : c.fields)
                if (lifetimeOf(f, INJECTION) != null)
                    queue.add(Type.getType(f.desc).getInternalName());
            // Its base classes' fields are its own
            for (var k = classes.get(c.superName); k != null; k = classes.get(k.superName))
                kept.add(k.name);
        }
        return kept;
    }

    private static boolean callsContainer(MethodNode m) {
        for (AbstractInsnNode insn : m.instructions)
            if (insn instanceof MethodInsnNode call && CONTAINER_CALLS.contains(call.name) && CONTAINERS.contains(call.owner))
                return true;
        return false;
    }

    private static boolean isHandler(ClassNode c, Map<String, ClassNode> classes) {
        for (var k = c; k != null; k = classes.get(k.superName))
            if (HANDLER_BASE.equals(k.superName))
                return true;
        return false;
    }

    private static AnnotationNode lifetimeOf(FieldNode f) {
        return lifetimeOf(f, ANNOTATION);
    }

    private static AnnotationNode lifetimeOf(FieldNode f, String desc) {
        for (var list : List.of(f.invisibleAnnotations == null ? List.<AnnotationNode>of() : f.invisibleAnnotations,
                f.visibleAnnotations == null ? List.<AnnotationNode>of() : f.visibleAnnotations))
            for (var a : list)
                if (desc.equals(a.desc))
                    return a;
        return null;
    }

    private static String value(AnnotationNode a, String name) {
        if (a.values == null)
            return null;
        for (int i = 0; i + 1 < a.values.size(); i += 2)
            if (name.equals(a.values.get(i))) {
                var v = a.values.get(i + 1);
                return v instanceof String[] e ? e[1] : String.valueOf(v);
            }
        return null;
    }

    private static Map<String, ClassNode> classes() throws IOException, URISyntaxException {
        var root = Path.of(Client.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var classes = new HashMap<String, ClassNode>();
        try (var files = Files.walk(root)) {
            for (var p : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".class"))::iterator) {
                var c = new ClassNode();
                new ClassReader(Files.readAllBytes(p)).accept(c, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
                classes.put(c.name, c);
            }
        }
        assertTrue(classes.size() > 100, "the mod's classes, from " + root);
        return classes;
    }
}
