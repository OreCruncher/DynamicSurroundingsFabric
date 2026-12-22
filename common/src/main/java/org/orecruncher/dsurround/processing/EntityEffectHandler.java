// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.libraries.IEntityEffectLibrary;
import org.orecruncher.dsurround.effects.entity.BurningEntities;
import org.orecruncher.dsurround.effects.entity.EntityEffectInfo;
import org.orecruncher.dsurround.effects.entity.HealthPopoffs;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.logging.IModLog;

public class EntityEffectHandler extends AbstractClientHandler {

    private final IEntityEffectLibrary entityEffectLibrary;
    // Ids of the entities ticked this pass; reused between ticks
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "cleared each tick")
    private final IntOpenHashSet tickedEntities = new IntOpenHashSet();
    private int entityCount;
    private int entityEffectsTicked;

    public EntityEffectHandler(Configuration config, IEntityEffectLibrary entityEffectLibrary, IModLog logger) {
        super("EntityEffect Handler", config, logger);

        this.entityEffectLibrary = entityEffectLibrary;
    }

    private int effectRange() {
        return this.config.entityEffects.entityEffectRange;
    }

    private int scanRange() {
        var range = this.effectRange();
        return range + (range >> 1);
    }

    @Override
    public void process(final Player player) {

        var world = player.level();

        this.entityCount = 0;
        this.entityEffectsTicked = 0;

        // Get living entities in the world. Since the API does some fancy tracking of entities, we create a box
        // larger than the normal range size.
        var worldBox = AABB.unitCubeFromLowerCorner(player.getEyePosition()).inflate(this.scanRange());
        var entitiesInRange = world.getEntitiesOfClass(LivingEntity.class, worldBox);

        // This will collect the list of entity IDs that we want to
        // keep track of. Entities not in this set can be removed from
        // the cache.
        var tickedEntities = this.tickedEntities;
        tickedEntities.clear();

        for (var entity : entitiesInRange) {
            this.entityCount++;
            var hasInfo = this.entityEffectLibrary.doesEntityEffectInfoExist(entity);
            var inRange = entity.closerThan(player, this.effectRange());
            EntityEffectInfo info = null;

            if (!hasInfo && entity.isAlive()) {
                // If it does not have info, but is alive, and is not a spectator, get info for it.
                if (inRange) {
                    info = this.entityEffectLibrary.getEntityEffectInfo(entity);
                }
            } else if (hasInfo) {
                // If it does have info, get whatever is currently cached
                info = this.entityEffectLibrary.getEntityEffectInfo(entity);
            }

            if (info != null && inRange && !entity.isSpectator()) {
                if (entity.isAlive()) {
                    tickedEntities.add(entity.getId());
                    if (!info.isDefault()) {
                        this.entityEffectsTicked++;
                        info.tick(entity);
                    }
                } else if (hasInfo && entity.isDeadOrDying()) {
                    // Its body stays a second, tipping over, before it is removed: effects that show on the body
                    // (a burning mob's flames) keep going until then
                    tickedEntities.add(entity.getId());
                    if (!info.isDefault())
                        info.tickDying(entity);
                }
            }
        }

        // Need to remove entities that were not ticked from the cache
        this.entityEffectLibrary.cleanCache(tickedEntities);
    }

    /**
     * Entity ids are only unique within one world, so cached info must not carry over to the next: kept through a
     * dimension change, an entity of the new level with an old one's id took its info (its effects, its burning) until
     * the info's next version.
     */
    @Override
    public void onWorldEnd() {
        this.entityEffectLibrary.clearCache();
        HealthPopoffs.clear();
    }

    @Override
    public void onDisconnect() {
        this.entityEffectLibrary.clearCache();
        HealthPopoffs.clear();
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        event.add(CollectDiagnosticsEvent.Section.Systems, "Entity effects (range %d/%d): entities %d, ticked %d, burning %d, pop-offs %d".formatted(this.effectRange(), this.scanRange(), this.entityCount, this.entityEffectsTicked, BurningEntities.count(), HealthPopoffs.count()));
    }
}
