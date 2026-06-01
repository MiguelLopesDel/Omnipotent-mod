package com.omnipotent.common.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Sealed-dimension chunk generator.
 *
 * Topology: standard overworld-style Perlin noise heightmap, but every solid
 * block is BEDROCK (no stone, no dirt, no biome surface).  Below the noise
 * surface terrain is filled with bedrock; above it is air.  The "sea" at
 * Y≤63 where the overworld would put water is also bedrock.
 *
 * Faithful port of the original 1.12.2 ChunkProviderModded (STONE=STONE2=FLUID=BEDROCK).
 */
public class SealedChunkGenerator extends ChunkGenerator {

    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState AIR     = Blocks.AIR.defaultBlockState();

    public static final int SEA_LEVEL    = 63;
    public static final int MIN_Y        = 0;
    public static final int GEN_DEPTH    = 256;

    // Noise scale constants matching original
    private static final float SCALE = 684.412f;

    public static final Codec<SealedChunkGenerator> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
            ).apply(instance, SealedChunkGenerator::new));

    public SealedChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ---- terrain generation ----

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structureManager, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            fillChunk(chunk, random);
            return chunk;
        }, executor);
    }

    private void fillChunk(ChunkAccess chunk, RandomState random) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        RandomSource rng = random.getOrCreateRandomFactory(new net.minecraft.resources.ResourceLocation("omnipotent", "sealed_chunk"))
                .at(chunk.getPos().getWorldPosition());

        PerlinNoise baseNoise   = PerlinNoise.create(rng, List.of(-15, -14, -13, -12, -11, -10, -9, -8));
        PerlinNoise heightNoise = PerlinNoise.create(rng, List.of(-15, -14, -13, -12));

        for (int lx = 0; lx < 16; lx++) {
            int wx = chunkX * 16 + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = chunkZ * 16 + lz;

                int height = computeHeight(wx, wz, baseNoise, heightNoise);

                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int y = MIN_Y; y < GEN_DEPTH; y++) {
                    pos.set(wx, y, wz);
                    BlockState state;
                    if (y <= rng.nextInt(5)) {
                        // random bedrock at the very bottom
                        state = BEDROCK;
                    } else if (y <= height) {
                        state = BEDROCK;
                    } else {
                        state = AIR;
                    }
                    chunk.setBlockState(pos, state, false);
                }
            }
        }
    }

    /**
     * Computes the terrain height at world X,Z using two octave Perlin noises,
     * producing overworld-like variation roughly between Y=55 and Y=80.
     */
    private int computeHeight(int wx, int wz, PerlinNoise base, PerlinNoise height) {
        double scale = SCALE;
        double n1 = base.getValue(wx / scale, 0, wz / scale) * 0.5 + 0.5;
        double n2 = height.getValue(wx / (scale * 2), 0, wz / (scale * 2)) * 0.25;
        // Map to Y range roughly matching original (sea at 63, hills to ~80)
        double h = SEA_LEVEL + n1 * 20 + n2 * 8;
        return (int) Math.max(MIN_Y, Math.min(GEN_DEPTH - 1, h));
    }

    // ---- surface / carvers ----

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager,
            RandomState random, ChunkAccess chunk) {
        // terrain is all bedrock, no biome surface replacement needed
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random,
            BiomeManager biomeManager, StructureManager structureManager,
            ChunkAccess chunk, GenerationStep.Carving step) {
        // no carvers — bedrock world is intentionally sealed (hence the name)
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        // void biome has no spawn entries — nothing to do
    }

    // ---- height queries ----

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type,
            LevelHeightAccessor level, RandomState random) {
        RandomSource rng = random.getOrCreateRandomFactory(new net.minecraft.resources.ResourceLocation("omnipotent", "sealed_height")).at(new BlockPos(x, 0, z));
        PerlinNoise base   = PerlinNoise.create(rng, List.of(-15, -14, -13, -12, -11, -10, -9, -8));
        PerlinNoise height = PerlinNoise.create(rng, List.of(-15, -14, -13, -12));
        return computeHeight(x, z, base, height) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        int height = getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
        BlockState[] column = new BlockState[GEN_DEPTH];
        for (int y = 0; y < GEN_DEPTH; y++) {
            column[y] = y <= height ? BEDROCK : AIR;
        }
        return new NoiseColumn(MIN_Y, column);
    }

    // ---- misc ----

    @Override
    public int getGenDepth() { return GEN_DEPTH; }

    @Override
    public int getSeaLevel() { return SEA_LEVEL; }

    @Override
    public int getMinY() { return MIN_Y; }

    @Override
    public void addDebugScreenInfo(java.util.List<String> info, RandomState random, BlockPos pos) {
        info.add("Sealed Dimension");
    }
}
