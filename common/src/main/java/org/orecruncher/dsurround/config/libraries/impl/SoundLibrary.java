// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.libraries.impl;

import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.UnboundedMapCodec;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.config.IndividualSoundConfigEntry;
import org.orecruncher.dsurround.config.SoundAction;
import org.orecruncher.dsurround.config.SoundConfigDefaults;
import org.orecruncher.dsurround.config.SoundMapping;
import org.orecruncher.dsurround.config.data.SoundMappingConfigRule;
import org.orecruncher.dsurround.config.data.SoundMetadataConfig;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.eventing.IReloadEvent;
import org.orecruncher.dsurround.gui.sound.ConfigSoundInstance;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.codec.CodecExtensions;
import org.orecruncher.dsurround.lib.compat.BlockCompat;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.lib.platform.IMinecraftDirectories;
import org.orecruncher.dsurround.lib.registry.Comparers;
import org.orecruncher.dsurround.lib.resources.DiscoveredResource;
import org.orecruncher.dsurround.lib.resources.ResourceUtilities;
import org.orecruncher.dsurround.sound.FootstepSounds;
import org.orecruncher.dsurround.sound.VolumeCategories;
import org.orecruncher.dsurround.sound.VolumeCategory;
import org.orecruncher.dsurround.sound.ISoundFactory;
import org.orecruncher.dsurround.sound.SoundFactory;
import org.orecruncher.dsurround.sound.SoundFactoryBuilder;
import org.orecruncher.dsurround.sound.SoundMetadata;

import static java.nio.file.StandardOpenOption.*;

/**
 * Scans a sounds.json file looking for sounds to register.
 */
public final class SoundLibrary implements ISoundLibrary {

    private static final String SOUNDS_JSON = "sounds.json";
    private static final String FACTORY_JSON = "sound_factories.json";
    private static final String SOUND_CONFIG_FILE = "soundconfig.json";
    private static final String SOUND_MAPPING_JSON = "sound_mappings.json";
    private static final UnboundedMapCodec<String, SoundMetadataConfig> SOUND_FILE_CODEC = Codec.unboundedMap(Codec.STRING, SoundMetadataConfig.CODEC);
    private static final Codec<List<SoundFactory>> FACTORY_FILE_CODEC = Codec.list(SoundFactory.CODEC);
    private static final Codec<List<IndividualSoundConfigEntry>> SOUND_CONFIG_CODEC = Codec.list(IndividualSoundConfigEntry.CODEC);
    private static final Codec<List<SoundMappingConfigRule>> SOUND_MAPPING_CODEC = Codec.list(SoundMappingConfigRule.CODEC);

    private static final Identifier MISSING_RESOURCE = Constants.asId("missing_sound");
    private static final SoundEvent MISSING = SoundEvent.createVariableRangeEvent(MISSING_RESOURCE);

    private static final Identifier THUNDER_SOUND = SoundEvents.LIGHTNING_BOLT_THUNDER.location();
    @Lifetime(Lifetime.Scope.GAME)
    private static final Set<String> SOUND_MAPPING_BLOCKED_MOBS = ImmutableSet.of("creeper");
    private static final DateTimeFormatter BACKUP_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final IModLog logger;
    private final Configuration config;
    private final Path soundConfigPath;
    // A missing sound may be asked for repeatedly; warn once per sound per reload
    private final LogThrottle<Identifier> missingSounds;
    // Used by mapSound() to look around a block. Client thread only, like the rest of the class.
    private final BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();

    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final Object2ObjectOpenHashMap<Identifier, SoundEvent> myRegistry = new Object2ObjectOpenHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final Object2ObjectOpenHashMap<Identifier, SoundMetadata> soundMetadata = new Object2ObjectOpenHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "rebuilt from soundconfig.json on each reload and save")
    private final Map<Identifier, IndividualSoundConfigEntry> individualSoundConfiguration = new Object2ObjectOpenHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload; the rest made on first use, one per sound")
    private final Map<Identifier, ISoundFactory> soundFactories = new Object2ObjectOpenHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "rebuilt from soundconfig.json on each reload and save")
    private final Set<Identifier> blockedSounds = new ObjectOpenHashSet<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "rebuilt from soundconfig.json on each reload and save")
    private final Set<Identifier> culledSounds = new ObjectOpenHashSet<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final Map<Identifier, SoundMapping> soundMappings = new Object2ObjectOpenHashMap<>();
    // Metadata for sounds that have none configured, built on first request instead of on every request
    // The category each sound is played in by the factory configured for it, the first such (see getSoundCategory)
    @Lifetime(value = Lifetime.Scope.GAME, note = "refilled on each resource reload")
    private final Map<Identifier, SoundSource> factoryCategories = new Object2ObjectOpenHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "rebuilt from soundconfig.json on each reload and save")
    private List<IndividualSoundConfigEntry> soundConfiguration = new ArrayList<>();
    private int version;

    public SoundLibrary(Configuration config, IModLog logger, IMinecraftDirectories directories) {
        this.logger = ModLog.createChild(logger, "SoundLibrary");
        this.missingSounds = LogThrottle.oncePerKey(this.logger, "missing sounds", "the next reload");
        this.config = config;
        this.myRegistry.defaultReturnValue(SoundLibrary.MISSING);
        this.soundMetadata.defaultReturnValue(new SoundMetadata());
        this.soundConfigPath = directories.getModConfigDirectory().resolve(SOUND_CONFIG_FILE);

        this.loadSoundConfiguration();
    }

    @Override
    public Stream<String> dump() {
        return this.myRegistry.values().stream()
                .sorted((c1, c2) -> Comparers.IDENTIFIER_NATURAL_COMPARABLE.compare(c1.location(), c2.location()))
                .map(Object::toString);
    }

    @Override
    public void reload(ResourceUtilities resourceUtilities, IReloadEvent.Scope scope) {
        if (scope == IReloadEvent.Scope.TAGS)
            return;

        // Forget cached data and reload
        this.version++;
        this.myRegistry.clear();
        this.soundMetadata.clear();
        this.soundFactories.clear();
        this.soundMappings.clear();
        this.factoryCategories.clear();
        SoundFactory.clearMusic();
        this.missingSounds.reset();
        this.loadSoundConfiguration();

        // Initializes the internal sound registry once all the other mods have
        // registered their sounds.
        BuiltInRegistries.SOUND_EVENT.forEach(se -> this.myRegistry.put(se.location(), se));

        // Gather resource pack sound files and process them to ensure metadata is collected.
        // Resource pack sounds generally replace existing registration, but this allows for new
        // sounds to be added client side.
        var soundFiles = resourceUtilities.findResources(SOUND_FILE_CODEC, SOUNDS_JSON);
        soundFiles.forEach(this::registerSoundFile);

        // The category volumes' sounds: those sounds.json files tag, and for footsteps every block's step sound, once
        // every mod's blocks are registered
        var tagged = new HashMap<Identifier, VolumeCategory>();
        this.soundMetadata.forEach((id, metadata) -> {
            if (metadata.getVolumeCategory() != null)
                tagged.put(id, metadata.getVolumeCategory());
        });
        VolumeCategories.rebuild(tagged);
        FootstepSounds.rebuild(tagged.entrySet().stream()
                .filter(e -> e.getValue() == VolumeCategory.FOOTSTEPS)
                .map(Map.Entry::getKey)
                .toList());

        // Gather the sound factory definitions. We scan the local data directory as well.
        var findResults = resourceUtilities.findModResources(FACTORY_FILE_CODEC, FACTORY_JSON);
        findResults.forEach(this::registerSoundFactories);

        // Load sound mapping information
        var soundMappings = resourceUtilities.findModResources(SOUND_MAPPING_CODEC, SOUND_MAPPING_JSON);
        soundMappings.forEach(this::registerSoundMappings);

        this.logger.info("Number of SoundEvents cached: %d", this.myRegistry.size());
        this.logger.info("Number of factories cached: %d", this.soundFactories.size());
        this.logger.info("Number of sound mappings cached: %d", this.soundMappings.size());
    }

    @Override
    public int getVersion() {
        return this.version;
    }

    @Override
    public SoundEvent getSound(final String sound) {
        return getSound(Identifier.parse(sound));
    }

    @Override
    public SoundEvent getSound(final Identifier sound) {
        Objects.requireNonNull(sound);
        final SoundEvent se = this.myRegistry.get(sound);
        if (se == SoundLibrary.MISSING) {
            this.missingSounds.warn(sound, "Unable to locate sound '%s'", sound);
        }
        return se;
    }

    @Override
    public Collection<SoundEvent> getRegisteredSoundEvents() {
        return this.myRegistry.values();
    }

    @Override
    public SoundMetadata getSoundMetadata(final Identifier sound) {
        var result = this.soundMetadata.get(Objects.requireNonNull(sound));
        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The category of the first factory configured to play it (sound_factories.json), or else a guess from its ID.
     * Remapped steps take the category of the step they replace, so a footstep's guess is the player's.
     */
    @Override
    public SoundSource getSoundCategory(final Identifier sound) {
        var category = this.factoryCategories.get(sound);
        return category != null ? category : estimateCategory(sound);
    }

    /**
     * A sound's likely category from its ID, for a sound no factory is configured for
     */
    static SoundSource estimateCategory(Identifier sound) {
        var path = sound.getPath();
        if (path.startsWith("music"))
            return SoundSource.MUSIC;
        if (path.startsWith("footsteps."))
            return SoundSource.PLAYERS;
        if (path.startsWith("block"))
            return SoundSource.BLOCKS;
        if (path.startsWith("entity") && path.endsWith("step"))
            return SoundSource.NEUTRAL;
        if (path.startsWith("entity"))
            return SoundSource.HOSTILE;
        if (path.startsWith("weather"))
            return SoundSource.WEATHER;
        // Including "ambient" sounds
        return SoundSource.AMBIENT;
    }

    @Override
    public Optional<ISoundFactory> getSoundFactory(Identifier factoryLocation) {
        return Optional.ofNullable(this.soundFactories.get(factoryLocation));
    }

    @Override
    public ISoundFactory getSoundFactoryOrDefault(Identifier factoryLocation) {
        return this.soundFactories.computeIfAbsent(factoryLocation, loc -> SoundFactoryBuilder.create(loc).build());
    }

    @Override
    public ISoundFactory getSoundFactoryForMusic(Music music) {
        return this.soundFactories.computeIfAbsent(music.sound().value().location(), loc -> SoundFactoryBuilder.create(music).build());
    }

    @Override
    public boolean isBlocked(final Identifier sound) {
        return this.blockedSounds.contains(Objects.requireNonNull(sound));
    }

    @Override
    public boolean isCulled(final Identifier sound) {
        return this.culledSounds.contains(Objects.requireNonNull(sound));
    }

    @Override
    public float getVolumeScale(SoundSource category, Identifier sound) {
        // Assume scaling of 1F. Basically, it would leave the volume alone.
        var scale = 1F;

        IndividualSoundConfigEntry entry = this.individualSoundConfiguration.get(Objects.requireNonNull(sound));

        // If there is an override from the sound config information, use that.
        if (entry != null && entry.isNotDefault()) {
            scale = entry.volumeScale / 100F;
        }


        // All done!
        return scale;
    }

    @Override
    public Collection<IndividualSoundConfigEntry> getIndividualSoundConfigs() {
        return this.soundConfiguration;
    }

    @Override
    public void saveIndividualSoundConfigs(Collection<IndividualSoundConfigEntry> configs) {
        this.soundConfiguration = configs.stream()
                .filter(IndividualSoundConfigEntry::isNotDefault)
                .collect(Collectors.toList());
        this.postProcess();
        this.save();
    }

    @Override
    public Optional<SoundInstance> mapSound(SoundInstance soundInstance) {

        // Sounds played from the sound config menu are not remapped
        if (soundInstance instanceof ConfigSoundInstance)
            return Optional.empty();

        var soundLocation = soundInstance.getIdentifier();

        // If it is a thunder sound, and replacement is not enabled, don't do anything
        if (THUNDER_SOUND.equals(soundLocation)) {
            if (!this.config.soundOptions.replaceThunderSounds)
                return Optional.empty();
        } else if (!this.config.soundOptions.remapSounds) {
            // If it is not a thunder sound and remap is disabled
            return Optional.empty();
        }

        var mappingRule = this.soundMappings.get(soundLocation);

        if (mappingRule != null) {
            // Get the BlockState of the block below the sound location if needed
            @Nullable
            BlockState blockState = null;
            if (mappingRule.isBlockStateNeeded()) {
                var level = GameUtils.getWorld().orElseThrow();
                var pos = BlockPos.containing(soundInstance.getX(), soundInstance.getY() + 0.25D, soundInstance.getZ()).below();
                blockState = level.getBlockState(pos);

                // If the block isn't solid (air has no collision either), we are hanging at a block edge. Scan around
                // looking for something that is solid. It's not perfect, but it's 90% down the center.
                if (!BlockCompat.isSolid(level, pos, blockState)) {
                    for (var dir : Direction.Plane.HORIZONTAL) {
                        var neighbor = this.neighborPos.setWithOffset(pos, dir);
                        blockState = level.getBlockState(neighbor);
                        if (BlockCompat.isSolid(level, neighbor, blockState))
                            break;
                    }
                }
            }

            var soundFactory = mappingRule
                    .findMatch(blockState)
                    .map(this::getSoundFactoryOrDefault);

            if (soundFactory.isPresent()) {
                // Need to force a sound to be selected so we can get the volume
                soundInstance.getOrResolve(GameUtils.getSoundManager());
                var volumeScale = soundInstance.getVolume();
                // In the category of the sound it replaces: a player's step stays on the Players slider, a zombie's on
                // Hostile, as the game's own steps are
                return Optional.of(soundFactory.get().createAtLocation(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ(), volumeScale, soundInstance.getSource()));
            }
        }

        return Optional.empty();
    }

    /**
     * Examines the sound location information to determine if it is a mob step sound, and then remaps to a block
     * sound similar to what happens with the player.
     */
    @Nullable
    private Identifier mapMobStepSound(SoundInstance soundInstance) {
        var soundLocation = soundInstance.getIdentifier();
        var path = soundLocation.getPath();
        if (path.startsWith("entity.") && path.endsWith("step")) {
            // Get the mob this sound is for. We do not want to convert mobs like creepers.
            var mobType = path.substring(7, path.indexOf('.', 7));
            if (!SOUND_MAPPING_BLOCKED_MOBS.contains(mobType)) {
                var level = GameUtils.getWorld().orElseThrow();
                var pos = BlockPos.containing(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()).below();
                soundLocation = level.getBlockState(pos).getSoundType().getStepSound().location();
                this.logger.debug("Mob sound remapping from %s to %s", soundInstance.getIdentifier(), soundLocation);
                return soundLocation;
            }
        }

        return null;
    }

    private void registerSoundFile(DiscoveredResource<Map<String, SoundMetadataConfig>> soundFile) {
        var result = soundFile.resourceContent();
        result.forEach((key, value) -> {
            // We want to register the sound regardless of having metadata.
            final Identifier loc = Identifier.fromNamespaceAndPath(soundFile.namespace(), key);
            if (!this.myRegistry.containsKey(loc)) {
                this.myRegistry.put(loc, SoundEvent.createVariableRangeEvent(loc));
            }
            if (!value.isDefault()) {
                final SoundMetadata data = new SoundMetadata(value);
                this.soundMetadata.put(loc, data);
                value.volumeCategory()
                        .filter(name -> data.getVolumeCategory() == null)
                        .ifPresent(name -> this.logger.warn("Sound %s: unknown ds_volume_category '%s'", loc, name));
            }
        });
        this.logger.debug("Registered %d sounds for namespace %s", soundFile.resourceContent().size(), soundFile.namespace());
    }

    private void registerSoundMappings(DiscoveredResource<List<SoundMappingConfigRule>> mappings) {
        for (var mapping : mappings.resourceContent()) {
            if (!this.soundMappings.containsKey(mapping.soundEvent())) {
                this.soundMappings.put(mapping.soundEvent(), SoundMapping.of(mapping));
            } else {
                // Need to merge rules
                var existingMapping = this.soundMappings.get(mapping.soundEvent());
                existingMapping.merge(mapping);
            }
        }
        this.logger.debug("Registered %d sound mappings for namespace %s", mappings.resourceContent().size(), mappings.namespace());
    }

    private void registerSoundFactories(DiscoveredResource<List<SoundFactory>> factories) {
        factories.resourceContent().forEach(factory -> {
            this.soundFactories.put(factory.getLocation(), factory);
            this.factoryCategories.putIfAbsent(factory.soundEvent().location(), factory.category());
        });
        this.logger.debug("Registered %d sound factories for namespace %s", factories.resourceContent().size(), factories.namespace());
    }

    /**
     * Loads soundconfig.json, or the defaults if there isn't one, and saves the result back (entries may have been
     * added, dropped or normalized).
     * <p>
     * The file is read strictly. If any of it can't be read (a typo after hand-editing, say), the original is first
     * copied to a timestamped backup next to it, so saving can never lose a player's settings. Whatever entries did
     * read are kept; if none did, the defaults are used.
     */
    private void loadSoundConfiguration() {
        this.soundConfiguration.clear();

        if (Files.exists(this.soundConfigPath)) {
            DataResult<List<IndividualSoundConfigEntry>> parsed;
            try {
                var content = Files.readString(this.soundConfigPath);
                parsed = SOUND_CONFIG_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(content));
            } catch (IOException | JsonParseException e) {
                parsed = DataResult.error(e::toString);
            }

            if (parsed.error().isPresent()) {
                var backup = this.backupSoundConfiguration();
                this.logger.warn("%s could not be read completely (%s); %s", SOUND_CONFIG_FILE,
                        parsed.error().get().message(),
                        backup != null ? "the original was saved as " + backup.getFileName() : "no backup could be made");
                parsed.resultOrPartial().ifPresentOrElse(this.soundConfiguration::addAll, this::addSoundConfigDefaults);
            } else {
                parsed.result().ifPresent(this.soundConfiguration::addAll);
            }
        } else {
            // First run: save the defaults so the player can edit them by hand
            this.addSoundConfigDefaults();
        }

        this.postProcess();

        // Save it out.  Config parameters may have been added/removed
        this.save();
    }

    /**
     * Copies soundconfig.json to soundconfig.json.<timestamp>.bak beside it. Returns the backup's path, or null if
     * the copy failed (which is logged).
     */
    private @Nullable Path backupSoundConfiguration() {
        var backup = this.soundConfigPath.resolveSibling(SOUND_CONFIG_FILE + "." + LocalDateTime.now().format(BACKUP_TIMESTAMP) + ".bak");
        try {
            Files.copy(this.soundConfigPath, backup);
            return backup;
        } catch (IOException e) {
            this.logger.error(e, "Unable to back up %s", SOUND_CONFIG_FILE);
            return null;
        }
    }

    private void addSoundConfigDefaults() {
        this.soundConfiguration.addAll(SoundConfigDefaults.entries());
    }

    /**
     * Rebuilds the lookup collections from soundConfiguration. Assumes soundConfiguration has been set.
     * <p>
     * The lookups are cleared first: they must reflect exactly the current list, or a sound put back to its
     * defaults (and so dropped from the list) would keep its old volume or cull setting.
     */
    private void postProcess() {
        this.individualSoundConfiguration.clear();
        this.blockedSounds.clear();
        this.culledSounds.clear();

        // One entry per sound; if a sound is listed more than once, the last entry wins
        var bySound = new LinkedHashMap<Identifier, IndividualSoundConfigEntry>();
        for (var e : this.soundConfiguration)
            bySound.put(e.soundEventId, e);
        this.soundConfiguration = new ArrayList<>(bySound.values());

        // Purge the list of anything that is a default
        this.soundConfiguration.removeIf(e -> !e.isNotDefault());
        // Sort the list naturally based on identity
        this.soundConfiguration.sort((e1, e2) -> Comparers.IDENTIFIER_NATURAL_COMPARABLE.compare(e1.soundEventId, e2.soundEventId));
        // Insert the entries into our lookup collections
        this.soundConfiguration.forEach(e -> {
            this.individualSoundConfiguration.put(e.soundEventId, e);
            if (e.action == SoundAction.BLOCK || e.volumeScale == 0)
                this.blockedSounds.add(e.soundEventId);
            if (e.action == SoundAction.CULL)
                this.culledSounds.add(e.soundEventId);
        });
    }

    private void save() {
        try {
            var result = CodecExtensions.serialize(SOUND_CONFIG_CODEC, this.soundConfiguration);
            if (result.isPresent()) {
                Files.writeString(this.soundConfigPath, result.get(), CREATE, WRITE, TRUNCATE_EXISTING);
            }
        } catch (Throwable t) {
            this.logger.error(t, "Unable to save sound configuration %s!", SOUND_CONFIG_FILE);
        }
    }
}
