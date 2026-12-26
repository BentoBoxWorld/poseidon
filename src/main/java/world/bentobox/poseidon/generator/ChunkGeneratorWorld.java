package world.bentobox.poseidon.generator;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Random;
import java.util.TreeMap;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.PerlinOctaveGenerator;
import org.eclipse.jdt.annotation.NonNull;

import world.bentobox.poseidon.Poseidon;

public class ChunkGeneratorWorld extends ChunkGenerator {

    private record FloorMats(Material base, Material top) {
    }

    /**
     * @param seaHeight sea height
     * @param seaFloor sea floor
     * @param waterBlock water material
     */
    private record WorldConfig(int seaHeight, int seaFloor, Material waterBlock) {
    }

    private final Poseidon addon;
    /**
     * From Minecraft 26.4 the server only takes the shape of the land from
     * {@link #generateNoise}, and cuts caves before {@link #generateSurface} instead of after it.
     */
    private final boolean shapeOnlyNoise;
    // We keep a single Random instance, but we will seed it properly in generateNoise()
    private final Random rand = new Random();

    private final Map<Environment, WorldConfig> seaConfig = new EnumMap<>(Environment.class);
    private static final Map<Environment, FloorMats> floorMats = Map.of(Environment.NETHER,
            new FloorMats(Material.NETHERRACK, Material.SOUL_SAND), Environment.NORMAL,
            new FloorMats(Material.SANDSTONE, Material.SAND), Environment.THE_END,
            new FloorMats(Material.END_STONE, Material.PURPUR_BLOCK));

    private static final int NOISE_MAX = 25;

    // Probability map for cave-filling blocks
    private static final Map<Material, Double> BASE_BLOCKS = Map.of(Material.STONE, 1D, Material.DIRT, 80D,
            Material.DIORITE, 0.05, Material.SANDSTONE, 1D, Material.SAND, 10D, Material.GRANITE, 0.05,
            Material.ANDESITE, 0.04, Material.COBBLESTONE, 0.25D, Material.AIR, 0.05);

    private final NavigableMap<Double, Material> baseBlockMap = new TreeMap<>();
    private PerlinOctaveGenerator gen;
    private PoseidonBlockPop blockPop;

    public ChunkGeneratorWorld(Poseidon addon) {
        this(addon, ServerVersion.isAtLeast(Bukkit.getBukkitVersion(), 26, 4));
    }

    /**
     * @param addon          Poseidon
     * @param shapeOnlyNoise true to generate for Minecraft 26.4 and later, false for older versions
     */
    ChunkGeneratorWorld(Poseidon addon, boolean shapeOnlyNoise) {
        super();
        this.addon = addon;
        this.shapeOnlyNoise = shapeOnlyNoise;

        // Store water & floor settings for each environment
        seaConfig.put(Environment.NORMAL, new WorldConfig(addon.getSettings().getSeaHeight(),
                addon.getSettings().getSeaFloor(), addon.getSettings().getWaterBlock()));
        seaConfig.put(Environment.NETHER, new WorldConfig(0, 0, addon.getSettings().getNetherWaterBlock()));
        seaConfig.put(Environment.THE_END, new WorldConfig(addon.getSettings().getEndSeaHeight(),
                addon.getSettings().getEndSeaFloor(), addon.getSettings().getEndWaterBlock()));
        buildProbabilityTree(BASE_BLOCKS);
    }

    /**
     * Build a probability TreeMap for selecting random block materials.
     */
    private NavigableMap<Double, Material> buildProbabilityTree(Map<Material, Double> probabilities) {
        double cumulativeProbability = 0.0;
        for (Map.Entry<Material, Double> entry : probabilities.entrySet()) {
            cumulativeProbability += entry.getValue();
            baseBlockMap.put(cumulativeProbability, entry.getKey());
        }
        return baseBlockMap;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        if (blockPop == null) {
            blockPop = new PoseidonBlockPop(addon);
        }
        return Collections.singletonList(blockPop);
    }

    /**
     * The main noise-generation method. We seed both the PerlinOctaveGenerator and
     * the local Random with the world's seed to ensure consistent terrain across restarts.
     */
    @Override
    public void generateNoise(@NonNull WorldInfo worldInfo, @NonNull Random random, int chunkX, int chunkZ,
            @NonNull ChunkData chunkData) {

        // Re-seed our local Random for consistency (avoids abrupt chunk border shifts across sessions).
        rand.setSeed(worldInfo.getSeed());

        // Now proceed with normal generation
        if (worldInfo.getEnvironment() == Environment.NORMAL) {
            WorldConfig wc = seaConfig.get(worldInfo.getEnvironment());
            int seaHeight = wc.seaHeight();
            if (seaHeight > worldInfo.getMinHeight()) {
                // Clear out above sea level
                chunkData.setRegion(0, wc.seaHeight() + 1, 0, 16, worldInfo.getMaxHeight(), 16, Material.AIR);
                // Fill water from sea floor up to sea level. Caves have to cut through the sea, because
                // generateCaves makes the islands there. From 26.4 they only cut solid blocks, so the sea
                // is solid until generateSurface.
                chunkData.setRegion(0, wc.seaFloor() + 1, 0, 16, wc.seaHeight() + 1, 16,
                        shapeOnlyNoise ? Material.STONE : wc.waterBlock());
                // Add noise-based floor variation
                addNoise(worldInfo, chunkX, chunkZ, chunkData);
            }
        }

        // NETHER environment
        if (worldInfo.getEnvironment() == Environment.NETHER || worldInfo.getEnvironment() == Environment.THE_END) {
            WorldConfig wc = seaConfig.get(worldInfo.getEnvironment());
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = worldInfo.getMinHeight(); y < worldInfo.getMaxHeight() - 1; y++) {
                        BlockData bd = chunkData.getBlockData(x, y, z);
                        if (bd.getMaterial() == Material.AIR) {
                            chunkData.setBlock(x, y, z, wc.waterBlock());
                        }
                        // Change Lava to Air boundaries to Magma block to prevent obsidian 
                        if (bd.getMaterial() == Material.LAVA
                                && chunkData.getBlockData(x, y + 1, z).getMaterial() == Material.AIR) {
                            chunkData.setBlock(x, y, z, Material.MAGMA_BLOCK);
                        }
                        // Make Fire still illuminate, but as a lamp
                        if (bd.getMaterial() == Material.FIRE) {
                            chunkData.setBlock(x, y, z, Material.REDSTONE_LAMP);
                        }
                        if (bd.getMaterial() == Material.SOUL_FIRE) {
                            chunkData.setBlock(x, y, z, Material.SOUL_LANTERN);
                        }
                    }
                }
            }
        }
    }

    /**
     * From Minecraft 26.4, turns the solid sea and sea floor into their real blocks. What the caves have
     * cut out is left open for {@link #generateCaves}. Older versions keep the blocks from
     * {@link #generateNoise}, so there is nothing to do.
     */
    @Override
    public void generateSurface(@NonNull WorldInfo worldInfo, @NonNull Random random, int chunkX, int chunkZ,
            @NonNull ChunkData chunkData) {
        if (!shapeOnlyNoise || worldInfo.getEnvironment() != Environment.NORMAL) {
            return;
        }
        WorldConfig wc = seaConfig.get(Environment.NORMAL);
        if (wc.seaHeight() <= worldInfo.getMinHeight()) {
            return;
        }
        FloorMats mats = floorMats.get(Environment.NORMAL);
        Random floorRandom = new Random(worldInfo.getSeed());
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int floorTop = floorTop(worldInfo, chunkX, chunkZ, x, z);
                for (int y = wc.seaFloor(); y < Math.max(floorTop, wc.seaHeight() + 1); y++) {
                    Material type = chunkData.getType(x, y, z);
                    boolean carved = type.isAir() || type == Material.WATER || type == Material.LAVA;
                    if (y < floorTop) {
                        // Always take the next random, so caves do not change the blocks around them
                        Material floor = floorRandom.nextBoolean() ? mats.top() : mats.base();
                        if (!carved) {
                            chunkData.setBlock(x, y, z, floor);
                        }
                    } else if (!carved) {
                        chunkData.setBlock(x, y, z, wc.waterBlock());
                    }
                }
            }
        }
    }

    /**
     * @return the first Y above the overworld sea floor in this column
     */
    private int floorTop(WorldInfo worldInfo, int chunkX, int chunkZ, int x, int z) {
        // Use PerlinOctaveGenerator for height variation
        double noiseVal = getNoiseGenerator(worldInfo).noise((double) (chunkX << 4) + x, (double) (chunkZ << 4) + z, 0.5, 0.5, true);
        return seaConfig.get(Environment.NORMAL).seaFloor() + NOISE_MAX + (int) (NOISE_MAX * noiseVal);
    }

    /**
     * Gets the Perlin generator, which is made from the world's seed the first time. Any generation step can be
     * the first one, because a chunk may have been saved half way through before a restart.
     */
    private PerlinOctaveGenerator getNoiseGenerator(WorldInfo worldInfo) {
        if (gen == null) {
            PerlinOctaveGenerator newGen = new PerlinOctaveGenerator(worldInfo.getSeed(), 8);
            newGen.setScale(1.0 / 30.0);
            gen = newGen;
        }
        return gen;
    }

    /**
     * Applies Perlin noise to shape the sea floor. The noise generator is already
     * seeded with the world seed, so it remains consistent across sessions.
     */
    private void addNoise(@NonNull WorldInfo worldInfo, int chunkX, int chunkZ, @NonNull ChunkData chunkData) {
        int seaFloor = seaConfig.get(worldInfo.getEnvironment()).seaFloor();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                // Fill blocks from the base seaFloor up to the top of the floor
                int floorTop = floorTop(worldInfo, chunkX, chunkZ, x, z);
                for (int y = seaFloor; y < floorTop; y++) {
                    // Use our seeded 'rand' to choose top or base block
                    chunkData.setBlock(x, y, z, rand.nextBoolean() ? floorMats.get(worldInfo.getEnvironment()).top()
                            : floorMats.get(worldInfo.getEnvironment()).base());
                }
            }
        }
    }

    @Override
    public boolean shouldGenerateNoise() {
        return true;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return true;
    }

    @Override
    public void generateCaves(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData chunkData) {
        if (worldInfo.getEnvironment() == Environment.NORMAL) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = addon.getSettings().getSeaFloor() + NOISE_MAX; y < Math
                            .min(addon.getSettings().getSeaHeight() + 1, worldInfo.getMaxHeight() - 1); y++) {
                        if (chunkData.getType(x, y, z) == Material.AIR) {
                            double randomValue = rand.nextDouble() * baseBlockMap.lastKey();
                            Material mat = baseBlockMap.ceilingEntry(randomValue).getValue();
                            // Convert top blocks to something else
                            if (y == addon.getSettings().getSeaHeight()) {
                                mat = switch (mat) {
                                case DIRT -> Material.GRASS_BLOCK;
                                case COBBLESTONE -> Material.DIRT;
                                case STONE -> Material.SAND;
                                default -> mat;
                                };
                            }
                            chunkData.setBlock(x, y, z, mat);
                            if (mat == Material.SAND) {
                                chunkData.setBlock(x, y - 1, z, Material.SANDSTONE);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean shouldGenerateCaves() {
        return addon.getSettings().isMakeCaves();
    }
    @Override
    public boolean shouldGenerateDecorations() {
        return addon.getSettings().isMakeDecorations();
    }
    @Override
    public boolean shouldGenerateMobs() {
        return true;
    }
    @Override
    public boolean shouldGenerateStructures() {
        return addon.getSettings().isMakeStructures();
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return addon.getBiomeProvider();
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }
}
