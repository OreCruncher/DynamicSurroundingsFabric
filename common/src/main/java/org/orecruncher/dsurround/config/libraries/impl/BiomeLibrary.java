// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.libraries.impl;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.attribute.BackgroundMusic;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.config.BiomeTrait;
import org.orecruncher.dsurround.config.ConfigServices;
import org.orecruncher.dsurround.config.SyntheticBiome;
import org.orecruncher.dsurround.config.biome.BiomeInfo;
import org.orecruncher.dsurround.config.biome.BiomeInfoBuilder;
import org.orecruncher.dsurround.config.biome.GameMusicRule;
import org.orecruncher.dsurround.config.biome.biometraits.BiomeTraits;
import org.orecruncher.dsurround.config.data.BiomeConfigRule;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.Lifetimes;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.function.Guard;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.lib.registry.RegistryUtils;
import org.orecruncher.dsurround.lib.resources.ResourceUtilities;
import org.orecruncher.dsurround.lib.scripting.Script;
import org.orecruncher.dsurround.lib.scripting.ScriptDefinitions;
import org.orecruncher.dsurround.runtime.BiomeConditionEvaluator;
import org.orecruncher.dsurround.runtime.IConditionEvaluator;
import org.orecruncher.dsurround.runtime.PlatformFunctions;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class BiomeLibrary implements IBiomeLibrary {

    // In the registry, but never generated, so left out of the biomes to check: TerraBlender's stands in for
    // biomes it places later
    @Lifetime(Lifetime.Scope.GAME)
    private static final Set<Identifier> NOT_GENERATED = Set.of(
            Identifier.fromNamespaceAndPath("terrablender", "deferred_placeholder"));

    // The id given a biome the client's registry doesn't hold (#221), rather than failing every tick
    static final Identifier UNREGISTERED = Identifier.fromNamespaceAndPath("dsurround", "unregistered");

    private static final String FILE_NAME = "biomes.json";
    private static final Codec<List<BiomeConfigRule>> CODEC = Codec.list(BiomeConfigRule.CODEC);

    private final IModLog logger;
    private final ISoundLibrary soundLibrary;
    private final ITagLibrary tagLibrary;
    // What each BiomeInfo is given; see services()
    @Nullable
    private ConfigServices services;
    private final BiomeConditionEvaluator biomeConditionEvaluator;

    // Mapping of biomes to their respective data
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final Map<SyntheticBiome, BiomeInfo> internalBiomes = new EnumMap<>(SyntheticBiome.class);

    /*
     * Info for real biomes, built on first use. Keyed by identity: Biome doesn't override equals/hashCode.
     *
     * Cleared on every reload, tag syncs included. Joining a world brings a new biome registry (new Biome objects)
     * followed by a tag sync, so that is where entries for the previous world's biomes are dropped. Because the map
     * is emptied whenever the version changes, an entry is never out of date. (A WeakHashMap can't do this job: each
     * BiomeInfo holds its Biome, so every value would keep its own key alive.)
     */
    @Lifetime(value = Lifetime.Scope.SESSION, note = "cleared on every reload and as the session ends")
    private final Map<Biome, BiomeInfo> biomes = new Reference2ObjectOpenHashMap<>(128);

    // Cached list of biome config rules.  Need to hold onto them
    // because they may be needed to handle a dynamic biome load.
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final ObjectArray<BiomeConfigRule> biomeConfigs = new ObjectArray<>(128);

    // A broken rule fails for every biome it is checked against, so each is reported once per reload rather than
    // once per biome
    private final LogThrottle<BiomeConfigRule> ruleFailures;

    // Biomes not in the registry get one line each, and a few at most, per reload
    private final LogThrottle<Biome> unregistered;

    // Applying the rules to a biome failing outside any one rule: a bug, so every one is logged, at most once per biome
    // per reload
    private final Guard applyRules;

    // The client's biome registry, if there is one; tests, which have no game, give their own
    Supplier<Optional<? extends Registry<Biome>>> biomeRegistry = () -> RegistryUtils.getRegistry(Registries.BIOME);

    // Current version of the configs that are loaded.
    private int version = 0;

    public BiomeLibrary(IModLog logger, PlatformFunctions platformFunctions, ISoundLibrary soundLibrary, ITagLibrary tagLibrary) {
        this.logger = ModLog.createChild(logger, "BiomeLibrary");
        this.soundLibrary = soundLibrary;
        this.tagLibrary = tagLibrary;
        this.ruleFailures = LogThrottle.oncePerKey(this.logger, "biome rule failures", "the next reload");
        this.unregistered = new LogThrottle<>(this.logger, "unregistered biomes", "the next reload", 1, 5);
        this.applyRules = Guard.named("Applying biome rules", this.logger, Guard.UNLIMITED);
        this.biomeConditionEvaluator = new BiomeConditionEvaluator(this, this.logger, platformFunctions);
        Lifetimes.watch("Biome library: biomes", this.biomes::size);
        // Leaving keeps nothing of the server's biomes: they waited for the next join's tag sync, or the game's end
        Lifetimes.onSessionEnd(() -> {
            this.biomes.clear();
            this.biomeConditionEvaluator.reset();
        });
    }

    @Override
    public void defineScripts(ScriptDefinitions definitions, Consumer<String> problems) {
        this.biomeConditionEvaluator.define(definitions, problems);
    }

    @Override
    public void reload(ResourceUtilities resourceUtilities, IReloadEvent.Scope scope) {

        this.version++;

        // Every scope: biome info depends on tags as well as rules, and a tag sync follows every new biome registry
        this.biomes.clear();
        this.ruleFailures.reset();
        this.unregistered.reset();
        this.applyRules.reset();
        this.biomeConditionEvaluator.reset();

        if (scope == IReloadEvent.Scope.TAGS) {
            this.logger.info("received tag update notification; version is now %d", this.version);
            return;
        }

        // Wipe out the internal biome cache.  These will be reset.
        this.internalBiomes.clear();
        this.biomeConfigs.clear();

        var findResults = resourceUtilities.findModResources(CODEC, FILE_NAME);
        findResults.forEach(result -> {
            this.biomeConfigs.addAll(result.resourceContent());
            // Still applied, but only added after the guesses: a tag file settles a trait before any guess
            var withTraits = result.resourceContent().stream().filter(rule -> rule.clearTraits() || !rule.traits().isEmpty()).count();
            if (withTraits > 0)
                this.logger.warn("%d biome rules from %s set or clear traits, which is deprecated: use tag files (dsconfigs/tags/worldgen/biome/is_<trait>.json) instead",
                        withTraits, result.namespace());
        });

        // Ensure they are in priority order where the least is towards the beginning
        // of the list.
        this.biomeConfigs.sort(Comparator.comparingInt(BiomeConfigRule::priority));

        for (var b : SyntheticBiome.values())
            initializeSyntheticBiome(b);

        this.logger.info("%d biome configs loaded; version is now %d", this.biomeConfigs.size(), this.version);
    }

    /**
     * What each BiomeInfo is given. Built on first use: the condition evaluator can't be given to this library when
     * it is created, as the evaluator's biome variables need this library (a cycle), but by the time biome info is
     * built, during a reload, everything has been created.
     */
    private ConfigServices services() {
        if (this.services == null)
            this.services = new ConfigServices(this.logger, this.soundLibrary, this.tagLibrary, ContainerManager.resolve(IConditionEvaluator.class));
        return this.services;
    }

    private void initializeSyntheticBiome(SyntheticBiome biome) {
        String match = "@" + biome.getName();
        var builder = new BiomeInfoBuilder(this.version, biome.getId(), biome.getName(), biome.getTraits(), this.services());

        for (var c : this.biomeConfigs) {
            if (c.biomeSelector().asString().equalsIgnoreCase(match)) {
                builder.apply(c);
            }
        }

        this.internalBiomes.put(biome, builder.build());
    }

    private static Registry<Biome> getActiveRegistry() {
        return RegistryUtils.getRegistry(Registries.BIOME).orElseThrow();
    }

    /**
     * The info if it has already been built, otherwise null. Never builds anything, so it is safe in places like
     * mixins that can run before the library is ready.
     */
    @Override
    public @Nullable BiomeInfo findBiomeInfo(Biome biome) {
        return this.biomes.get(biome);
    }

    @Override
    public BiomeInfo getBiomeInfo(Biome biome) {
        var info = this.biomes.get(biome);
        return info != null ? info : this.buildInfo(biome);
    }

    private BiomeInfo buildInfo(Biome biome) {
        var registered = registeredId(this.biomeRegistry.get(), biome);
        if (registered.isEmpty())
            this.unregistered.warn(biome, "A biome the client's registry doesn't hold (%s) plays as %s, as another mod handed the level a biome of its own",
                    biome, UNREGISTERED);
        var id = registered.orElse(UNREGISTERED);
        var name = getBiomeName(id);
        BiomeTraits traits = registered.isPresent()
                ? BiomeTraits.from(id, biome, this.tagLibrary)
                : BiomeTraits.fromUnregistered(id, biome, this.tagLibrary);

        // The rule selectors are checked against the builder, so the info isn't needed until it is finished
        final var builder = new BiomeInfoBuilder(this.version, id, name, traits, biome, this.services());

        // Collect any trait changes into the trait collection before applying
        // general rules as these traits can influence decisions. Each rule's own failure is reported by the rule; a
        // failure outside them still leaves the biome built, so it isn't tried again on every lookup.
        this.applyRules.run(() -> this.applyTraits(biome, builder), id);

        // Apply rule configs
        this.applyRules.run(() -> this.applyRuleConfigs(biome, builder), id);

        // The game's music last, so a rule clearing sounds doesn't take it away
        this.applyRules.run(() -> this.applyGameMusic(biome, builder), id);

        final var result = builder.build();
        this.biomes.put(biome, result);
        return result;
    }

    @Override
    public int getVersion() {
        return this.version;
    }

    @Override
    public BiomeInfo getBiomeInfo(SyntheticBiome biome) {
        return this.internalBiomes.get(biome);
    }

    @Override
    public Object eval(Biome biome, Script script) {
        var info = this.getBiomeInfo(biome);
        return this.biomeConditionEvaluator.eval(biome, info, script);
    }

    // A rule that throws is reported once per reload and skipped; the rest still apply
    private void applyTraits(Biome biome, BiomeInfoBuilder builder) {
        RuleGuard.forEach(this.getNonSyntheticBiomeRules(rule -> !rule.traits().isEmpty()),
                rule -> {
                    if (this.biomeConditionEvaluator.check(biome, builder, rule.biomeSelector()))
                        builder.mergeTraits(rule);
                },
                (rule, t) -> this.ruleFailures.error(rule, t, "Unable to apply traits from rule [%s]", rule));
    }

    private void applyRuleConfigs(Biome biome, BiomeInfoBuilder builder) {
        RuleGuard.forEach(this.getNonSyntheticBiomeRules(rule -> rule.traits().isEmpty()),
                rule -> {
                    if (this.biomeConditionEvaluator.check(biome, builder, rule.biomeSelector()))
                        builder.apply(rule);
                },
                (rule, t) -> this.ruleFailures.error(rule, t, "Unable to process biome rule [%s]", rule));
    }

    private void applyGameMusic(Biome biome, BiomeInfoBuilder builder) {
        var own = backgroundMusic(biome.getAttributes());
        // Of the dimensions, only the overworld has creative music
        var dimension = builder.getTraits().contains(BiomeTrait.OVERWORLD) ? overworldMusic() : null;
        GameMusicRule.of(own, dimension, this.soundLibrary).ifPresent(builder::apply);
    }

    private static @Nullable BackgroundMusic backgroundMusic(EnvironmentAttributeMap attributes) {
        return attributes.contains(EnvironmentAttributes.BACKGROUND_MUSIC)
                ? attributes.applyModifier(EnvironmentAttributes.BACKGROUND_MUSIC, BackgroundMusic.EMPTY)
                : null;
    }

    // From the registry, as a data pack may change it
    private static BackgroundMusic overworldMusic() {
        return RegistryUtils.getRegistry(Registries.DIMENSION_TYPE)
                .flatMap(registry -> registry.getOptional(BuiltinDimensionTypes.OVERWORLD))
                .map(DimensionType::attributes)
                .map(BiomeLibrary::backgroundMusic)
                .orElse(BackgroundMusic.OVERWORLD);
    }

    private Iterable<BiomeConfigRule> getNonSyntheticBiomeRules(Predicate<BiomeConfigRule> filter) {
        // Filter out synthetic biome data
        return this.biomeConfigs.stream()
                .filter(c -> !c.biomeSelector().asString().startsWith("@"))
                .filter(filter)
                .toList();
    }

    /**
     * The biome's id in the client's registry, or empty if the registry doesn't hold it: a mod (on a loader bridge, as
     * in #221) can hand the level a biome object of its own, and failing on it crashed every tick.
     */
    static Optional<Identifier> registeredId(Optional<? extends Registry<Biome>> registry, Biome biome) {
        return registry.flatMap(r -> r.getResourceKey(biome))
                .map(ResourceKey::identifier);
    }

    @Override
    public String getBiomeName(Identifier id) {
        final String fmt = String.format("biome.%s.%s", id.getNamespace(), id.getPath());
        return Language.getInstance().getOrDefault(fmt);
    }

    @Override
    public Stream<String> dump() {
        var realBiomes = getActiveRegistry()
                .stream()
                .map(this::getBiomeInfo)
                .map(BiomeInfo::toString)
                .sorted();

        var fakeBiomes = this.internalBiomes.values()
                .stream()
                .map(BiomeInfo::toString)
                .sorted();

        return Stream.of(realBiomes, fakeBiomes, biomesToCheck()).flatMap(Function.identity());
    }

    /**
     * The biomes whose traits should be checked (see {@link BiomeCheck}): guessed from music, grass or name, or no
     * dimension or kind at all. Those a tag file would settle. By id, so each mod's are together. In single player,
     * dimensions are checked against the world's generation, biomes it never generates are left out, and each
     * dimension's biomes are listed after.
     */
    private Stream<String> biomesToCheck() {
        var generation = generation();
        var ownDimensions = new HashSet<String>();
        RegistryUtils.getRegistry(Registries.DIMENSION_TYPE)
                .ifPresent(types -> types.keySet().forEach(id -> ownDimensions.add(id.getNamespace())));
        ownDimensions.remove("minecraft");

        var notGenerated = new int[1];
        var lines = getActiveRegistry()
                .stream()
                .map(this::getBiomeInfo)
                .filter(info -> !NOT_GENERATED.contains(info.getBiomeId()))
                .sorted(Comparator.comparing(info -> info.getBiomeId().toString()))
                .<String>mapMulti((info, out) -> {
                    Set<Identifier> generatedIn = null;
                    if (generation != null) {
                        generatedIn = generation.biomeDimensions().get(info.getBiomeId());
                        if (generatedIn == null) {
                            notGenerated[0]++;
                            return;
                        }
                    }
                    var notes = BiomeCheck.notes(info.getTraits(), generatedIn, ownDimensions.contains(info.getBiomeId().getNamespace()));
                    if (!notes.isEmpty())
                        out.accept("  " + info.getBiomeId() + ": " + String.join("; ", notes));
                })
                .toList();

        var header = lines.isEmpty()
                ? "Biomes to check: none"
                : "Biomes to check (%d): traits guessed from music, grass or name, or no dimension or kind (a tag file would settle them)".formatted(lines.size());
        var source = generation == null
                ? "Dimensions are guessed in multiplayer; a dump in single player checks them against the world's generation"
                : "Dimensions checked against this world's generation; %d %s it never generates %s left out".formatted(
                        notGenerated[0], notGenerated[0] == 1 ? "biome" : "biomes", notGenerated[0] == 1 ? "is" : "are");
        var result = Stream.concat(Stream.of(header, source), lines.stream());
        if (generation != null)
            result = Stream.concat(result, generation.describe());
        return result;
    }

    /**
     * Which biomes each dimension generates, from the integrated server; null in multiplayer, where the client isn't
     * told. A dimension that hasn't been visited is included: its generator is set up with the world.
     */
    private static @Nullable Generation generation() {
        var server = GameUtils.getMC().getSingleplayerServer();
        if (server == null)
            return null;
        var dimensions = new TreeMap<Identifier, List<Identifier>>(Comparator.comparing(Identifier::toString));
        var biomeDimensions = new HashMap<Identifier, Set<Identifier>>();
        server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).entrySet().forEach(stem -> {
            var dimension = stem.getKey().identifier();
            var biomes = new ArrayList<Identifier>();
            for (var biome : stem.getValue().generator().getBiomeSource().possibleBiomes())
                biome.unwrapKey().ifPresent(key -> {
                    biomes.add(key.identifier());
                    biomeDimensions.computeIfAbsent(key.identifier(), k -> new HashSet<>()).add(dimension);
                });
            biomes.sort(Comparator.comparing(Identifier::toString));
            dimensions.put(dimension, biomes);
        });
        return new Generation(dimensions, biomeDimensions);
    }

    /**
     * @param dimensions      each dimension's biomes
     * @param biomeDimensions each biome's dimensions
     */
    private record Generation(Map<Identifier, List<Identifier>> dimensions,
                              Map<Identifier, Set<Identifier>> biomeDimensions) {
        Stream<String> describe() {
            var lines = new ArrayList<String>();
            lines.add("Biomes each dimension generates (this world)");
            this.dimensions.forEach((dimension, biomes) -> {
                lines.add("  %s (%d)".formatted(dimension, biomes.size()));
                biomes.forEach(biome -> lines.add("    " + biome));
            });
            return lines.stream();
        }
    }
}
