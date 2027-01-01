// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import net.minecraft.world.entity.LivingEntity;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.effects.IEntityEffect;
import org.orecruncher.dsurround.effects.entity.*;
import org.orecruncher.dsurround.effects.footprints.FootprintEffect;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum EntityEffectType {
    UNKNOWN("unknown", entity -> null),
    BOW_PULL("bow_pull", entity -> getInstance(BowUseEffect.class)),
    FROST_BREATH("frost_breath", entity -> getInstance(BreathEffect.class)),
    ANIMAL_BREATH("animal_breath", entity -> getInstance(AnimalBreathEffect.class)),
    PLAYER_TOOLBAR("player_toolbar", entity -> getInstance(ToolbarEffect.class)),
    PLAYER_JUMP("player_jump", entity -> getInstance(PlayerJumpEffect.class)),
    ITEM_SWING("item_swing", entity -> getInstance(ItemSwingEffect.class)),
    BRUSH_STEP("brush_step", entity -> getInstance(StepThroughBrushEffect.class)),
    BURNING("burning", entity -> getInstance(BurningEffect.class)),
    HEALTH_POPOFF("health_popoff", entity -> getInstance(HealthPopoffEffect.class)),
    FOOTPRINTS("footprints", entity -> getInstance(FootprintEffect.class)),
    WATER_SPLASH("water_splash", entity -> getInstance(WaterSplashEffect.class)),
    WATER_BOB("water_bob", entity -> getInstance(WaterBobEffect.class));

    // A new one each time: each entity's effects keep their own state
    private static IEntityEffect getInstance(Class<? extends IEntityEffect> clazz) {
        return ContainerManager.create(clazz);
    }

    @Lifetime(Lifetime.Scope.GAME)
    private static final Map<String, EntityEffectType> BY_NAME = Arrays.stream(values()).collect(Collectors.toMap(EntityEffectType::getName, (category) -> category));
    public static final Codec<EntityEffectType> CODEC = Codec.STRING.comapFlatMap(DataResult.partialGet(BY_NAME::get, () -> "unknown entity effect"), d -> d.name);

    private final String name;
    private final Function<LivingEntity, IEntityEffect> factory;
    private BooleanSupplier enabled;

    EntityEffectType(String name, Function<LivingEntity, IEntityEffect> factory) {
        this.name = name;
        this.factory = factory;
    }

    public String getName() {
        return this.name;
    }

    public boolean isEnabled() {
        return this.enabled.getAsBoolean();
    }

    public Optional<IEntityEffect> produce(LivingEntity entity) {
        if (this.isEnabled()) {
            return Optional.ofNullable(this.factory.apply(entity));
        }
        return Optional.empty();
    }

    public static EntityEffectType byName(String name) {
        return BY_NAME.get(name);
    }

    private void setConfigProvider(BooleanSupplier supplier) {
        this.enabled = supplier;
    }

    static {
        Configuration.EntityEffects config = ContainerManager.resolve(Configuration.EntityEffects.class);
        UNKNOWN.setConfigProvider(() -> false);
        BOW_PULL.setConfigProvider(() -> config.enableBowPull);
        FROST_BREATH.setConfigProvider(() -> config.enableBreathEffect);
        ANIMAL_BREATH.setConfigProvider(() -> config.enableBreathEffect && config.enableAnimalBreath);
        PLAYER_TOOLBAR.setConfigProvider(() -> config.enablePlayerToolbarEffect);
        PLAYER_JUMP.setConfigProvider(() -> config.enableJumpSound);
        ITEM_SWING.setConfigProvider(() -> config.enableSwingEffect);
        BURNING.setConfigProvider(() -> config.enableBurningEffect);
        HEALTH_POPOFF.setConfigProvider(() -> config.enableDamagePopoffs);
        FOOTPRINTS.setConfigProvider(() -> config.enableFootprints);
        // Off for a mod ringing the water itself
        WATER_SPLASH.setConfigProvider(() -> config.enableSplashRings && !FeatureConflict.ENTITY_WATER_RINGS.isBlocked());
        WATER_BOB.setConfigProvider(() -> config.enableBobbingRings && !FeatureConflict.ENTITY_WATER_RINGS.isBlocked());

        if (FeatureConflict.FOOTSTEP_EFFECTS.isBlocked())
            BRUSH_STEP.setConfigProvider(() -> false);
        else
            BRUSH_STEP.setConfigProvider(() -> config.enableBrushStepEffect);
    }

}
