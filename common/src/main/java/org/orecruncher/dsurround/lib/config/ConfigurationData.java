// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import com.google.gson.JsonObject;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.eventing.IConfigChangedEvent;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.di.IServiceContainer;
import org.orecruncher.dsurround.lib.platform.ModInformation;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Base class for a configuration persisted as JSON. Fields marked {@link Property} make up the specification, which
 * drives the config screen and the checks applied when the file is loaded.
 * <p>
 * When loaded, the file is read if it exists, values are checked against the specification (out of range values are
 * clamped and missing ones replaced with their defaults), and the result is written back, so the file always has
 * every current property. A file that can't be read is kept, renamed, rather than overwritten.
 * <p>
 * Each property's {@link Comment} is written above it in the file as a {@code //} comment. Comments in the file are
 * allowed when reading, but they are rewritten from the annotations on every save, so hand-written ones are lost.
 */
public abstract class ConfigurationData {

    // A refused move of the saved file over the old one is tried this many times, waiting 10, 20, 30... ms between
    private static final int MOVE_ATTEMPTS = 5;
    private static final long MOVE_RETRY_MILLIS = 10;
    private static final DateTimeFormatter BACKUP_SUFFIX = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    @Lifetime(value = Lifetime.Scope.GAME, note = "one a configuration class")
    private static final Map<Class<? extends ConfigurationData>, Collection<ConfigElement<?>>> SPECIFICATIONS = new IdentityHashMap<>();
    @Lifetime(value = Lifetime.Scope.GAME, note = "one a configuration class")
    private static final Map<Class<? extends ConfigurationData>, ConfigurationData> CONFIGS = new IdentityHashMap<>();

    // Where the configuration is saved. Set when it is loaded.
    transient Path configFilePath;
    // Offered by the config screen and commands; set from outside (see setPresets). Read on the client thread, and
    // set on reload, which may be another.
    @Lifetime(value = Lifetime.Scope.GAME, note = "replaced as the configs load")
    private transient volatile List<ConfigPreset> presets = List.of();

    protected ConfigurationData() {
    }

    /**
     * Gets the configuration, loading it from the mod's config folder the first time.
     *
     * @throws IllegalStateException if it can't be created
     */
    @SuppressWarnings("unchecked")
    public static <T extends ConfigurationData> @NotNull T getConfig(Class<T> clazz) {
        synchronized (CONFIGS) {
            var config = CONFIGS.get(clazz);
            if (config == null) {
                config = load(clazz, computePath(clazz));
                CONFIGS.put(clazz, config);
            }
            return (T) config;
        }
    }

    /**
     * Gets the specification for the configuration class, creating it the first time.
     *
     * @throws IllegalStateException if the class can't be processed
     */
    public static <T extends ConfigurationData> @NotNull Collection<ConfigElement<?>> getSpecification(Class<T> clazz) {
        synchronized (SPECIFICATIONS) {
            return SPECIFICATIONS.computeIfAbsent(clazz, ConfigProcessor::generateAccessors);
        }
    }

    private static Path computePath(Class<?> clazz) {
        var placement = clazz.getAnnotation(ConfigPlacement.class);
        if (placement == null)
            throw new IllegalStateException(String.format("Configuration class '%s' must have a @ConfigPlacement annotation", clazz.getName()));
        return ModInformation.getConfigPath(placement.folderName()).resolve(placement.fileName() + ".json");
    }

    /**
     * Loads the configuration from {@code path}, checks it against the specification, and writes it back. Doesn't
     * raise {@link IConfigChangedEvent#EVENT}: nothing has changed from the point of view of the rest of the mod.
     * <p>
     * If the file exists but can't be read, it is renamed (see {@link #backupUnreadableFile}) and the defaults are
     * used, so the user's settings can be recovered by hand.
     *
     * @throws IllegalStateException if the class can't be created or processed
     */
    static <T extends ConfigurationData> T load(Class<T> clazz, Path path) {
        // The specification comes from a freshly constructed instance, so it holds the defaults
        var specification = getSpecification(clazz);

        T config = null;
        // False if the file couldn't be read or renamed out of the way; writing would then destroy it
        boolean writeBack = true;
        if (Files.exists(path)) {
            try (BufferedReader reader = Files.newBufferedReader(path)) {
                var tree = CommentedJson.readTree(reader);
                // Properties that have moved to another group keep the values set at their old place
                if (tree instanceof JsonObject object) {
                    var file = path.getFileName().toString();
                    MovedProperties.apply(object, specification,
                            (from, to) -> Library.LOGGER.info("%s: '%s' has moved to '%s'; keeping its value", file, from, to));
                }
                config = CommentedJson.fromTree(tree, clazz);
            } catch (Exception e) {
                Library.LOGGER.error(e, "Unable to read configuration file %s", path);
                writeBack = backupUnreadableFile(path);
            }
        }

        if (config == null)
            config = ConfigProcessor.createPrototype(clazz);

        config.configFilePath = path;
        ConfigProcessor.repair(specification, config, path.getFileName().toString());

        // Write it back: properties may have been added, removed or corrected
        if (writeBack) {
            try {
                config.write();
            } catch (IOException e) {
                Library.LOGGER.error(e, "Unable to save configuration %s", path);
            }
        }
        return config;
    }

    /**
     * Renames a file that couldn't be read, so writing the defaults doesn't destroy it. The name gets a ".bad"
     * suffix and a timestamp, e.g. "dsurround.json.20261002-142233.bad".
     *
     * @return true if it was renamed
     */
    private static boolean backupUnreadableFile(Path path) {
        var backup = backupPath(path, LocalDateTime.now());
        try {
            Files.move(path, backup, StandardCopyOption.REPLACE_EXISTING);
            Library.LOGGER.warn("Configuration file %s could not be read; it has been renamed to %s and the defaults used", path, backup.getFileName());
            return true;
        } catch (IOException e) {
            Library.LOGGER.error(e, "Unable to rename unreadable configuration file %s; the defaults are used, but not saved over it", path);
            return false;
        }
    }

    static Path backupPath(Path path, LocalDateTime time) {
        return path.resolveSibling(path.getFileName() + "." + time.format(BACKUP_SUFFIX) + ".bad");
    }

    public Collection<ConfigElement<?>> getSpecification() {
        return getSpecification(this.getClass());
    }

    /**
     * The configuration's presets, in the order the config screen and commands offer them; none until some are set.
     */
    public List<ConfigPreset> getPresets() {
        return this.presets;
    }

    /**
     * Sets the presets on offer: the mod reads them from its configuration files, and sets them again when they
     * reload.
     */
    public void setPresets(List<ConfigPreset> presets) {
        this.presets = List.copyOf(presets);
    }

    /**
     * The preset with this id, if the configuration has one.
     */
    public Optional<ConfigPreset> getPreset(String id) {
        return this.getPresets().stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /**
     * Applies a preset (see {@link ConfigPreset#apply}) and saves the configuration. A value the preset couldn't
     * apply as listed is logged.
     *
     * @return how many values the preset couldn't apply as listed
     */
    public int applyPreset(ConfigPreset preset) {
        var problems = preset.apply(this);
        for (var problem : problems)
            Library.LOGGER.warn("Preset '%s': %s", preset.id(), problem);
        this.save();
        return problems.size();
    }

    /**
     * The configuration's top-level groups of settings: the objects held by its property group fields, in the order
     * they are declared. Lets each be registered with the dependency container, so a class can be given just the
     * group it needs, without a list that must be kept up to date by hand.
     */
    public List<Object> getGroups() {
        var groups = new ArrayList<>();
        for (var element : this.getSpecification())
            if (element instanceof ConfigElement.PropertyGroup group)
                groups.add(group.getInstance(this));
        return groups;
    }

    /**
     * Registers the configuration, and each of its top-level groups of settings, with {@code container}.
     */
    public void registerWith(IServiceContainer container) {
        container.registerSingleton(this);
        for (var group : this.getGroups())
            container.registerSingleton(group);
    }

    /**
     * The root of the configuration's translation keys: the screen title is "root.title", and each property is
     * "root.name". See {@link TranslationRoot}.
     */
    public String getTranslationRoot() {
        return translationRootOf(this.getClass());
    }

    static String translationRootOf(Class<?> clazz) {
        var annotation = clazz.getAnnotation(TranslationRoot.class);
        return annotation != null ? annotation.value() : Constants.MOD_ID;
    }

    /**
     * Saves the configuration to disk and raises {@link IConfigChangedEvent#EVENT}. The event is raised even if
     * writing fails: the values in memory have changed either way.
     */
    public void save() {
        try {
            this.write();
        } catch (IOException e) {
            Library.LOGGER.error(e, "Unable to save configuration %s", this.configFilePath);
        }
        IConfigChangedEvent.EVENT.invoker().onChange(this);
    }

    /**
     * Writes the configuration to its file. Written to a temporary file which then replaces the real one, so a
     * crash part way through leaves the previous file intact.
     */
    void write() throws IOException {
        if (this.configFilePath == null)
            throw new IOException("Configuration " + this.getClass().getName() + " was not loaded from a file");

        var parent = this.configFilePath.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        var temp = Files.createTempFile(parent, this.configFilePath.getFileName().toString(), ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temp)) {
                writer.write(CommentedJson.write(this));
            }
            replace(temp, this.configFilePath);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Moves {@code temp} over {@code target}. On Windows the move is refused while another program has the target
     * open, as a virus scanner or the search indexer briefly does with a file just written (seen as a config save
     * failing, now and then, in the tests), so a refused move is tried again a few times before giving up.
     */
    private static void replace(Path temp, Path target) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (AccessDeniedException e) {
                if (attempt == MOVE_ATTEMPTS)
                    throw e;
                try {
                    Thread.sleep(MOVE_RETRY_MILLIS * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
