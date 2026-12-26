package world.bentobox.poseidon.generator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.World.Environment;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.generator.WorldInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import world.bentobox.poseidon.CommonTestSetup;

class ChunkGeneratorWorldTest extends CommonTestSetup {

    private static final int MIN = -64;
    private static final int MAX = 128;
    private static final int SEA_FLOOR = -10;
    private static final int SEA_HEIGHT = 62;
    /** The highest that noise can make the sea floor */
    private static final int FLOOR_LIMIT = SEA_FLOOR + 50;
    private static final int CHUNK_X = 3;
    private static final int CHUNK_Z = -2;

    private final Random random = new Random(1);
    private WorldInfo worldInfo;
    private Blocks blocks;

    /**
     * Chunk data that is backed by an array
     */
    private static class Blocks {
        private final Material[] types = new Material[16 * 16 * (MAX - MIN)];
        private final Map<Material, BlockData> blockData = new EnumMap<>(Material.class);
        private final ChunkData data = stub(ChunkData.class);

        Blocks(Material fill) {
            Arrays.fill(types, fill);
            when(data.getType(anyInt(), anyInt(), anyInt()))
                    .thenAnswer(i -> get(i.getArgument(0), i.getArgument(1), i.getArgument(2)));
            when(data.getBlockData(anyInt(), anyInt(), anyInt()))
                    .thenAnswer(i -> toData(get(i.getArgument(0), i.getArgument(1), i.getArgument(2))));
            doAnswer(i -> {
                set(i.getArgument(0), i.getArgument(1), i.getArgument(2), i.getArgument(3));
                return null;
            }).when(data).setBlock(anyInt(), anyInt(), anyInt(), any(Material.class));
            doAnswer(i -> {
                for (int x = i.getArgument(0); x < i.<Integer>getArgument(3); x++) {
                    for (int y = i.getArgument(1); y < i.<Integer>getArgument(4); y++) {
                        for (int z = i.getArgument(2); z < i.<Integer>getArgument(5); z++) {
                            set(x, y, z, i.getArgument(6));
                        }
                    }
                }
                return null;
            }).when(data).setRegion(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), any(Material.class));
        }

        private BlockData toData(Material type) {
            BlockData bd = blockData.get(type);
            if (bd == null) {
                bd = stub(BlockData.class);
                when(bd.getMaterial()).thenReturn(type);
                blockData.put(type, bd);
            }
            return bd;
        }

        private static int index(int x, int y, int z) {
            return ((y - MIN) * 16 + x) * 16 + z;
        }

        Material get(int x, int y, int z) {
            return types[index(x, y, z)];
        }

        void set(int x, int y, int z, Material type) {
            types[index(x, y, z)] = type;
        }

        Set<Material> layer(int y) {
            Set<Material> result = EnumSet.noneOf(Material.class);
            result.addAll(Arrays.asList(types).subList(index(0, y, 0), index(0, y + 1, 0)));
            return result;
        }
    }

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setSeaFloor(SEA_FLOOR);
        settings.setSeaHeight(SEA_HEIGHT);
        worldInfo = stub(WorldInfo.class);
        when(worldInfo.getMinHeight()).thenReturn(MIN);
        when(worldInfo.getMaxHeight()).thenReturn(MAX);
        when(worldInfo.getSeed()).thenReturn(1234L);
        when(worldInfo.getEnvironment()).thenReturn(Environment.NORMAL);
        blocks = new Blocks(Material.AIR);
    }

    private void noise(ChunkGeneratorWorld gen, Blocks to) {
        gen.generateNoise(worldInfo, random, CHUNK_X, CHUNK_Z, to.data);
    }

    private void surface(ChunkGeneratorWorld gen, Blocks to) {
        gen.generateSurface(worldInfo, random, CHUNK_X, CHUNK_Z, to.data);
    }

    /** @return the finished sea, as versions before 26.4 make it */
    private Blocks olderVersion() {
        Blocks result = new Blocks(Material.AIR);
        noise(new ChunkGeneratorWorld(addon, false), result);
        return result;
    }

    @Test
    void testOverworldSea() {
        noise(new ChunkGeneratorWorld(addon, false), blocks);
        assertEquals(Set.of(Material.AIR), blocks.layer(SEA_FLOOR - 1));
        assertEquals(Set.of(Material.SAND, Material.SANDSTONE), blocks.layer(SEA_FLOOR));
        for (int y = FLOOR_LIMIT; y <= SEA_HEIGHT; y++) {
            assertEquals(Set.of(Material.WATER), blocks.layer(y));
        }
        for (int y = SEA_HEIGHT + 1; y < MAX; y++) {
            assertEquals(Set.of(Material.AIR), blocks.layer(y));
        }
    }

    @Test
    void testOverworldSeaIsTheSameAfterRestart() {
        assertArrayEquals(olderVersion().types, olderVersion().types);
    }

    @Test
    void testOlderVersionsDoNothingInSurface() {
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, false);
        noise(gen, blocks);
        surface(gen, blocks);
        assertArrayEquals(olderVersion().types, blocks.types);
    }

    @Test
    void testServerVersionPicksTheMode() {
        // The mock server is older than 26.4, so the sea has to be water straight away
        noise(new ChunkGeneratorWorld(addon), blocks);
        assertArrayEquals(olderVersion().types, blocks.types);
    }

    @Test
    void testShapeOnlyNoiseIsSolidUpToSeaLevel() {
        noise(new ChunkGeneratorWorld(addon, true), blocks);
        for (int y = SEA_FLOOR; y <= SEA_HEIGHT; y++) {
            assertTrue(blocks.layer(y).stream().allMatch(Material::isSolid), "Not solid at " + y);
        }
        assertEquals(Set.of(Material.AIR), blocks.layer(SEA_HEIGHT + 1));
    }

    @Test
    void testShapeOnlySurfaceMakesTheSameSeaAsOlderVersions() {
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, true);
        noise(gen, blocks);
        serverKeepsOnlyTheShape();
        surface(gen, blocks);
        assertArrayEquals(olderVersion().types, blocks.types);
    }

    /** From 26.4 the server turns every solid block of the noise step into stone */
    private void serverKeepsOnlyTheShape() {
        Arrays.setAll(blocks.types, i -> blocks.types[i].isSolid() ? Material.STONE : blocks.types[i]);
    }

    /**
     * A chunk can be saved between the two steps. After a restart, the surface step is then the first one that
     * the generator gets.
     */
    @Test
    void testShapeOnlySurfaceWithoutNoiseStepFirst() {
        noise(new ChunkGeneratorWorld(addon, true), blocks);
        surface(new ChunkGeneratorWorld(addon, true), blocks);
        assertArrayEquals(olderVersion().types, blocks.types);
    }

    @ParameterizedTest
    @EnumSource(value = Material.class, names = { "AIR", "CAVE_AIR", "WATER", "LAVA" })
    void testShapeOnlySurfaceLeavesCavesOpen(Material carved) {
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, true);
        Material[] expected = olderVersion().types;
        noise(gen, blocks);
        // One cave through the sea floor and one through the sea
        for (int y : List.of(SEA_FLOOR, SEA_HEIGHT - 5)) {
            for (int x = 4; x < 8; x++) {
                blocks.set(x, y, 5, carved);
                expected[Blocks.index(x, y, 5)] = carved;
            }
        }
        surface(gen, blocks);
        assertArrayEquals(expected, blocks.types);
    }

    @ParameterizedTest
    @EnumSource(value = Environment.class, names = { "NETHER", "THE_END" })
    void testShapeOnlySurfaceIsOnlyForTheOverworld(Environment env) {
        when(worldInfo.getEnvironment()).thenReturn(env);
        blocks = new Blocks(Material.STONE);
        surface(new ChunkGeneratorWorld(addon, true), blocks);
        assertArrayEquals(new Blocks(Material.STONE).types, blocks.types);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void testNoSeaBelowTheWorld(boolean shapeOnlyNoise) {
        settings.setSeaHeight(MIN);
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, shapeOnlyNoise);
        blocks = new Blocks(Material.STONE);
        noise(gen, blocks);
        surface(gen, blocks);
        assertArrayEquals(new Blocks(Material.STONE).types, blocks.types);
    }

    @ParameterizedTest
    @EnumSource(value = Environment.class, names = { "NETHER", "THE_END" })
    void testNetherAndEndAreFlooded(Environment env) {
        when(worldInfo.getEnvironment()).thenReturn(env);
        blocks.set(1, 10, 1, Material.NETHERRACK);
        blocks.set(2, 10, 2, Material.FIRE);
        blocks.set(3, 10, 3, Material.SOUL_FIRE);
        // Lava lake that is two deep
        blocks.set(4, 10, 4, Material.LAVA);
        blocks.set(4, 11, 4, Material.LAVA);

        noise(new ChunkGeneratorWorld(addon, false), blocks);

        assertEquals(Material.WATER, blocks.get(0, 10, 0));
        assertEquals(Material.NETHERRACK, blocks.get(1, 10, 1));
        assertEquals(Material.REDSTONE_LAMP, blocks.get(2, 10, 2));
        assertEquals(Material.SOUL_LANTERN, blocks.get(3, 10, 3));
        assertEquals(Material.LAVA, blocks.get(4, 10, 4));
        assertEquals(Material.MAGMA_BLOCK, blocks.get(4, 11, 4));
    }

    @Test
    void testCavesInTheSeaBecomeIslands() {
        new ChunkGeneratorWorld(addon, false).generateCaves(worldInfo, random, CHUNK_X, CHUNK_Z, blocks.data);

        assertEquals(Set.of(Material.AIR), blocks.layer(SEA_HEIGHT + 1));
        Set<Material> top = blocks.layer(SEA_HEIGHT);
        assertTrue(top.contains(Material.GRASS_BLOCK));
        assertFalse(top.contains(Material.STONE));
        assertFalse(top.contains(Material.COBBLESTONE));
        assertTrue(blocks.layer(SEA_HEIGHT - 1).contains(Material.DIRT));
        // Sand always has something to rest on
        for (int y = SEA_FLOOR + 25; y <= SEA_HEIGHT; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    if (blocks.get(x, y, z) == Material.SAND) {
                        assertEquals(Material.SANDSTONE, blocks.get(x, y - 1, z));
                    }
                }
            }
        }
    }

    @Test
    void testCavesLeaveTheSeaAlone() {
        blocks = new Blocks(Material.WATER);
        new ChunkGeneratorWorld(addon, false).generateCaves(worldInfo, random, CHUNK_X, CHUNK_Z, blocks.data);
        assertArrayEquals(new Blocks(Material.WATER).types, blocks.types);
    }

    @Test
    void testCavesOnlyInTheOverworld() {
        when(worldInfo.getEnvironment()).thenReturn(Environment.NETHER);
        new ChunkGeneratorWorld(addon, false).generateCaves(worldInfo, random, CHUNK_X, CHUNK_Z, blocks.data);
        assertArrayEquals(new Blocks(Material.AIR).types, blocks.types);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void testGenerationSteps(boolean enabled) {
        settings.setMakeCaves(enabled);
        settings.setMakeDecorations(enabled);
        settings.setMakeStructures(enabled);
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, false);
        assertEquals(enabled, gen.shouldGenerateCaves());
        assertEquals(enabled, gen.shouldGenerateDecorations());
        assertEquals(enabled, gen.shouldGenerateStructures());
        assertTrue(gen.shouldGenerateNoise());
        assertTrue(gen.shouldGenerateSurface());
        assertTrue(gen.shouldGenerateMobs());
        assertTrue(gen.canSpawn(world, 0, 0));
    }

    @Test
    void testPopulatorAndBiomeProvider() {
        PoseidonBiomeProvider provider = mock(PoseidonBiomeProvider.class);
        when(addon.getBiomeProvider()).thenReturn(provider);
        ChunkGeneratorWorld gen = new ChunkGeneratorWorld(addon, false);
        assertSame(provider, gen.getDefaultBiomeProvider(worldInfo));
        List<BlockPopulator> populators = gen.getDefaultPopulators(world);
        assertEquals(1, populators.size());
        assertInstanceOf(PoseidonBlockPop.class, populators.get(0));
        assertSame(populators.get(0), gen.getDefaultPopulators(world).get(0));
    }
}
