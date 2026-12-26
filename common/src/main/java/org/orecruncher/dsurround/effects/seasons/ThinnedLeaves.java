// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.mixins.core.MixinSpriteContentsAccessor;
import org.orecruncher.dsurround.profiling.SectionBuildSamples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Leaves thinning out in late autumn and winter (see {@link LeafThinning} for how bare, and when). Each leaf texture in
 * the block atlas gets thinned copies as the atlas is stitched (MixinSpriteLoader), and as a chunk is built a leaf
 * block's quads are swapped for ones drawn with the copy its patch calls for. The game's own leaf textures stay as
 * they are, so items, particles and anything drawn outside a chunk keep their leaves.
 * <p>
 * The block being built comes from the loop in {@code SectionCompiler.compile} (MixinSectionCompiler), or Sodium's
 * block renderer (MixinSodiumBlockRenderer), and its quads from {@code SimpleModelWrapper.getQuads}
 * (MixinSimpleModelWrapper): vanilla's mesher, Fabric API's renderer and Sodium all read a model's quads there, so all
 * are covered, mods' plain JSON leaves too. Another mod that builds chunks itself, or leaves with a model of their own,
 * aren't, and those leaves stay full.
 * <p>
 * Leaf textures are known by name ({@code leaves} in their path), with gaps in them and no translucent pixels: a
 * texture with no gaps is drawn solid, where a hole would show the color under it. A copy only replaces a quad drawn
 * with cutout. Whether a block's leaves thin at all is {@link SeasonalTints}' to say: leaves (by tag), not evergreen,
 * in a biome with seasons.
 */
public final class ThinnedLeaves {

    /**
     * The stage of a leaf block left out altogether: its leaf quads aren't drawn
     */
    public static final int REMOVED = LeafThinning.STAGES + 1;

    private static final String NAMESPACE = "dsurround";
    private static final String FOLDER = "block/thinned/";

    /**
     * The block being built on this thread: set for each block of the section, cleared once the section is done
     */
    private static final class Meshing {
        @Nullable BlockState state;
        @Nullable BlockGetter blocks;
        int x, y, z;
        // Its stage, worked out at its first quads; -1 until then
        int stage = -1;
        final BlockPos.MutableBlockPos scratch = new BlockPos.MutableBlockPos();
        // A model's quad list as each stage draws it, for the atlas it was made with
        final Map<List<BakedQuad>, List<BakedQuad>[]> lists = new IdentityHashMap<>();
        int generation = -1;
    }

    // The quad lists kept by a builder thread before it starts over: the game's leaf models have a few hundred
    private static final int MAX_LISTS = 4096;

    private static final ThreadLocal<Meshing> MESHING = ThreadLocal.withInitial(Meshing::new);

    // The thinned copies' names for each leaf texture, from the stitch under way, and then each leaf sprite's copies
    // in the atlas it made, by the sprite itself (identity: the models' quads hold these very sprites)
    @Lifetime(value = Lifetime.Scope.GAME, note = "set as the block atlas is stitched, emptied once it is")
    private static volatile Map<Identifier, Identifier[]> stitching = Map.of();
    @Lifetime(value = Lifetime.Scope.GAME, note = "replaced as the block atlas is stitched (resource reload)")
    private static volatile Map<TextureAtlasSprite, TextureAtlasSprite[]> sprites = Map.of();
    private static volatile int generation;

    private ThinnedLeaves() {
    }

    /**
     * Whether the block atlas has thinned leaves
     */
    public static boolean available() {
        return !sprites.isEmpty();
    }

    // ---- Stitching the block atlas ----------------------------------------------------------------------------

    /**
     * From MixinSpriteLoader, as an atlas is about to be stitched: for the block atlas, the sprites with each leaf
     * texture's thinned copies added
     */
    public static List<SpriteContents> withThinned(Identifier atlas, List<SpriteContents> contents) {
        if (!TextureAtlas.LOCATION_BLOCKS.equals(atlas))
            return contents;
        var names = new HashMap<Identifier, Identifier[]>();
        var result = new ArrayList<>(contents);
        for (var sprite : contents) {
            if (!isLeafTexture(sprite))
                continue;
            try {
                var copies = thin(sprite);
                var copyNames = new Identifier[copies.size()];
                for (int i = 0; i < copies.size(); i++)
                    copyNames[i] = copies.get(i).name();
                result.addAll(copies);
                names.put(sprite.name(), copyNames);
            } catch (RuntimeException e) {
                Library.LOGGER.error(e, "Unable to make thinned leaves of %s", sprite.name());
            }
        }
        stitching = names;
        return result;
    }

    /**
     * From MixinSpriteLoader, once an atlas is stitched: for the block atlas, which sprites are each leaf sprite's
     * thinned copies
     * <p>
     * Published here, on the reload's worker, before the reload applies: until it does, sections are built with the old
     * models, whose sprites aren't in the new map, so leaves are drawn full for the rest of the reload (mostly under the
     * loading overlay). Never the wrong copies: a sprite is found only by the new models' own sprites.
     */
    public static void stitched(Identifier atlas, SpriteLoader.Preparations preparations) {
        if (!TextureAtlas.LOCATION_BLOCKS.equals(atlas))
            return;
        var regions = preparations.regions();
        var found = new IdentityHashMap<TextureAtlasSprite, TextureAtlasSprite[]>();
        stitching.forEach((name, copyNames) -> {
            var sprite = regions.get(name);
            if (sprite == null)
                return;
            var copies = new TextureAtlasSprite[copyNames.length];
            for (int i = 0; i < copyNames.length; i++) {
                copies[i] = regions.get(copyNames[i]);
                if (copies[i] == null)
                    return;
            }
            found.put(sprite, copies);
        });
        stitching = Map.of();
        sprites = found;
        generation++;
        Library.LOGGER.info("Thinned leaves made for %d leaf textures", found.size());
    }

    static boolean isLeafTexture(SpriteContents sprite) {
        if (!sprite.name().getPath().contains("leaves") || sprite.isAnimated())
            return false;
        var transparency = sprite.transparency();
        return transparency.hasTransparent() && !transparency.hasTranslucent();
    }

    private static List<SpriteContents> thin(SpriteContents sprite) {
        var accessor = (MixinSpriteContentsAccessor) sprite;
        var image = accessor.dsurround$originalImage();
        int width = sprite.width();
        int height = sprite.height();
        if (image.format() != NativeImage.Format.RGBA || image.getWidth() != width || image.getHeight() != height)
            return List.of();

        var pixels = new int[width * height];
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
                pixels[y * width + x] = image.getPixel(x, y);
        int[] drops = LeafThinning.dropStages(pixels, width, height, sprite.name().hashCode());

        // The copies are mipmapped as the original is (leaves' dark_cutout)
        var metadata = Optional.of(new TextureMetadataSection(false, false, accessor.dsurround$mipmapStrategy(), accessor.dsurround$alphaCutoffBias()));
        var copies = new ArrayList<SpriteContents>(LeafThinning.STAGES);
        NativeImage copy = null;
        try {
            for (int stage = 1; stage <= LeafThinning.STAGES; stage++) {
                copy = new NativeImage(width, height, false);
                copy.copyFrom(image);
                for (int i = 0; i < drops.length; i++)
                    if (drops[i] != 0 && drops[i] <= stage)
                        copy.setPixel(i % width, i / width, 0);
                copies.add(new SpriteContents(copyName(sprite.name(), stage), new FrameSize(width, height), copy, Optional.empty(), List.of(), metadata));
                copy = null;
            }
        } catch (RuntimeException e) {
            // The copies made so far are native memory the atlas will never free: the sprite is left as it is
            if (copy != null)
                copy.close();
            copies.forEach(SpriteContents::close);
            throw e;
        }
        return copies;
    }

    static Identifier copyName(Identifier name, int stage) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, FOLDER + name.getNamespace() + "/" + name.getPath() + "_" + stage);
    }

    // ---- Building chunks --------------------------------------------------------------------------------------

    /**
     * From MixinSectionCompiler (or MixinSodiumBlockRenderer), for each block of a section being built
     *
     * @param cutoutLeaves whether the compiler building it draws leaves as cutout: Fast leaves are drawn solid, where a
     *                     thinned copy's cleared pixels show black, and a removed leaf leaves a hole. The look's
     *                     thinning follows the setting a tick late, and the compilers made after a change don't wait
     */
    public static void meshing(BlockGetter blocks, BlockState state, BlockPos pos, boolean cutoutLeaves) {
        if (!SeasonalTints.look().thinning())
            return;
        var meshing = MESHING.get();
        if (!cutoutLeaves) {
            meshing.state = null;
            meshing.blocks = null;
            return;
        }
        meshing.blocks = blocks;
        meshing.state = state;
        meshing.x = pos.getX();
        meshing.y = pos.getY();
        meshing.z = pos.getZ();
        meshing.stage = -1;
    }

    /**
     * From MixinSectionCompiler (or Sodium's mixins), once a section is built: what is asked for after this isn't for
     * its blocks
     */
    public static void meshed() {
        var meshing = MESHING.get();
        meshing.state = null;
        meshing.blocks = null;
    }

    /**
     * From MixinSimpleModelWrapper: a model's quads, as the block being built draws them
     */
    public static List<BakedQuad> quads(List<BakedQuad> quads) {
        if (quads.isEmpty())
            return quads;
        var look = SeasonalTints.look();
        if (!look.thinning())
            return quads;
        var meshing = MESHING.get();
        var state = meshing.state;
        var blocks = meshing.blocks;
        if (state == null || blocks == null)
            return quads;
        // While /dsprofile records, in a sampled section build (SectionBuildSamples): every call counted, a call for
        // each face, and the block's stage, worked out on its first, timed. Not every call: two clock reads each were
        // most of a call's time
        SectionBuildSamples.thinningList();
        if (meshing.stage < 0) {
            long began = SectionBuildSamples.workStarted();
            try {
                meshing.stage = SeasonalTints.thinningStage(look, blocks, state, meshing.x, meshing.y, meshing.z, meshing.scratch);
            } finally {
                SectionBuildSamples.thinningEnded(began);
            }
        }
        if (meshing.stage == 0)
            return quads;

        int current = generation;
        if (meshing.generation != current || meshing.lists.size() >= MAX_LISTS) {
            // A new atlas, or a model handing out a new list each call (a mod's dynamic model): those would pile up
            // for the thread's life, as the builder threads are never let go
            meshing.lists.clear();
            meshing.generation = current;
        }
        var byStage = meshing.lists.computeIfAbsent(quads, ThinnedLeaves::thinnedLists);
        return byStage[meshing.stage - 1];
    }

    @SuppressWarnings("unchecked")
    private static List<BakedQuad>[] thinnedLists(List<BakedQuad> quads) {
        var copies = sprites;
        var result = (List<BakedQuad>[]) new List[REMOVED];
        for (int stage = 1; stage <= REMOVED; stage++) {
            List<BakedQuad> list = new ArrayList<>(quads.size());
            boolean changed = false;
            for (var quad : quads) {
                var info = quad.materialInfo();
                var thinned = info.layer() == ChunkSectionLayer.CUTOUT ? copies.get(info.sprite()) : null;
                if (thinned == null) {
                    list.add(quad);
                    continue;
                }
                changed = true;
                // A block left out loses its leaves, and keeps anything else its model has (a mod's fruit)
                if (stage < REMOVED)
                    list.add(withSprite(quad, thinned[stage - 1]));
            }
            result[stage - 1] = changed ? List.copyOf(list) : quads;
        }
        return result;
    }

    /**
     * The quad drawn with another sprite of the same size, the same part of it
     */
    static BakedQuad withSprite(BakedQuad quad, TextureAtlasSprite to) {
        var info = quad.materialInfo();
        var from = info.sprite();
        var material = new BakedQuad.MaterialInfo(to, info.layer(), info.itemRenderType(), info.itemGlintRenderType(),
                info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), info.lightEmission());
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                remap(quad.packedUV0(), from, to), remap(quad.packedUV1(), from, to),
                remap(quad.packedUV2(), from, to), remap(quad.packedUV3(), from, to),
                quad.direction(), material);
    }

    private static long remap(long packed, TextureAtlasSprite from, TextureAtlasSprite to) {
        float u = (UVPair.unpackU(packed) - from.getU0()) / (from.getU1() - from.getU0());
        float v = (UVPair.unpackV(packed) - from.getV0()) / (from.getV1() - from.getV0());
        return UVPair.pack(to.getU0() + u * (to.getU1() - to.getU0()), to.getV0() + v * (to.getV1() - to.getV0()));
    }
}
