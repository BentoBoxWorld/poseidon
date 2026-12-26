package world.bentobox.poseidon.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.TreeType;
import org.bukkit.World.Environment;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Villager;
import org.bukkit.entity.boat.MangroveChestBoat;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.LootTables;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import world.bentobox.poseidon.CommonTestSetup;

class PoseidonBlockPopTest extends CommonTestSetup {

    private static final int SEA_HEIGHT = 62;
    /** Where these are in the list of water mobs */
    private static final int DROWNED = 0;
    private static final int GLOW_SQUID = 3;

    @Mock
    private WorldInfo worldInfo;
    @Mock
    private LimitedRegion region;
    @Mock
    private BlockData water;
    private final UUID worldId = UUID.randomUUID();
    private MockedStatic<Bukkit> mockedBukkit;

    /**
     * Random that always gives the same number, or the highest one allowed if that is lower
     */
    private static class FixedRandom extends Random {
        private static final long serialVersionUID = 1L;
        private final int number;

        FixedRandom(int number) {
            this.number = number;
        }

        @Override
        public int nextInt(int bound) {
            return Math.min(number, bound - 1);
        }

        @Override
        public double nextDouble() {
            return 0D;
        }
    }

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setSeaHeight(SEA_HEIGHT);
        settings.setMobsPerChunk(2);
        settings.setTreeTypes(Map.of());
        settings.setIslandTrees(100);
        settings.setTurtleEggs(0);
        settings.setFisherman(0);
        when(worldInfo.getUID()).thenReturn(worldId);
        when(worldInfo.getMaxHeight()).thenReturn(128);
        when(worldInfo.getEnvironment()).thenReturn(Environment.NORMAL);
        when(water.getMaterial()).thenReturn(Material.WATER);
        when(region.isInRegion(anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(world.getDifficulty()).thenReturn(Difficulty.NORMAL);
        mockedBukkit = mockStatic(Bukkit.class, CALLS_REAL_METHODS);
        mockedBukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(world);
        mockedBukkit.when(() -> Bukkit.getLootTable(any())).thenAnswer(i -> {
            LootTable table = stub(LootTable.class);
            when(table.getKey()).thenReturn(i.getArgument(0, NamespacedKey.class));
            return table;
        });
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        mockedBukkit.close();
        super.tearDown();
    }

    private void populate(Random random) {
        new PoseidonBlockPop(addon).populate(worldInfo, random, 1, -1, region);
    }

    private void populateNether(int mob) {
        when(worldInfo.getEnvironment()).thenReturn(Environment.NETHER);
        when(region.getBlockData(anyInt(), anyInt(), anyInt())).thenReturn(water);
        populate(new FixedRandom(mob));
    }

    @Test
    void testNetherMobs() {
        populateNether(DROWNED);
        verify(region, times(2)).spawnEntity(new Location(world, 16, 0, -16), EntityType.DROWNED);
    }

    @Test
    void testNetherMobsNeedWater() {
        when(water.getMaterial()).thenReturn(Material.NETHERRACK);
        populateNether(DROWNED);
        verify(region, never()).spawnEntity(any(), any());
    }

    @Test
    void testNoNetherMonstersOnPeaceful() {
        when(world.getDifficulty()).thenReturn(Difficulty.PEACEFUL);
        populateNether(DROWNED);
        verify(region, never()).spawnEntity(any(), any());
    }

    @Test
    void testNetherSquidOnPeaceful() {
        when(world.getDifficulty()).thenReturn(Difficulty.PEACEFUL);
        populateNether(GLOW_SQUID);
        verify(region, times(2)).spawnEntity(any(), eq(EntityType.GLOW_SQUID));
    }

    /**
     * The world is not known to the server while it is being created
     */
    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = { "PEACEFUL", "HARD" })
    void testNetherUsesConfiguredDifficultyDuringWorldCreation(Difficulty difficulty) {
        mockedBukkit.when(() -> Bukkit.getWorld(worldId)).thenReturn(null);
        settings.setDifficulty(difficulty);
        populateNether(DROWNED);
        verify(region, times(difficulty == Difficulty.PEACEFUL ? 0 : 2)).spawnEntity(any(), eq(EntityType.DROWNED));
    }

    @Test
    void testNetherSpawnFailureIsIgnored() {
        when(region.spawnEntity(any(), any(EntityType.class))).thenThrow(new IllegalStateException("peaceful"));
        populateNether(DROWNED);
        // It went on to the next mob
        verify(region, times(2)).spawnEntity(any(), any(EntityType.class));
    }

    @Test
    void testIslandCenterIsRaisedAndPlanted() {
        settings.setTreeTypes(Map.of(TreeType.BIRCH, 5D));
        when(region.getType(anyInt(), anyInt(), anyInt())).thenReturn(Material.STONE);
        populate(new FixedRandom(0));
        verify(region, times(256)).setType(anyInt(), eq(SEA_HEIGHT + 1), anyInt(), eq(Material.GRASS_BLOCK));
        verify(region).generateTree(eq(new Location(world, 16, SEA_HEIGHT + 2D, -16)), any(Random.class),
                eq(TreeType.BIRCH));
        verify(region, times(256)).generateTree(any(), any(Random.class), eq(TreeType.BIRCH));
    }

    /** Stripes of land and water, so all land is next to water */
    private void shore(Material land) {
        when(region.getType(anyInt(), anyInt(), anyInt()))
                .thenAnswer(i -> i.<Integer>getArgument(0) % 2 == 0 ? land : Material.WATER);
    }

    @Test
    void testTreesOnTheShore() {
        settings.setTreeTypes(Map.of(TreeType.BIRCH, 5D));
        shore(Material.GRASS_BLOCK);
        populate(new FixedRandom(0));
        verify(region, times(128)).generateTree(any(), any(Random.class), eq(TreeType.BIRCH));
        verify(region, never()).setType(anyInt(), anyInt(), anyInt(), any());
    }

    @Test
    void testTurtleEggsAreLimited() {
        settings.setTurtleEggs(100);
        shore(Material.SAND);
        populate(new FixedRandom(0));
        verify(region, times(8)).setType(anyInt(), eq(SEA_HEIGHT + 1), anyInt(), eq(Material.TURTLE_EGG));
    }

    @Test
    void testNoTurtleEggs() {
        shore(Material.SAND);
        populate(new FixedRandom(0));
        verify(region, never()).setType(anyInt(), anyInt(), anyInt(), any());
    }

    @Test
    void testNothingOutsideTheRegion() {
        settings.setFisherman(100);
        when(region.isInRegion(anyInt(), anyInt(), anyInt())).thenReturn(false);
        populate(new FixedRandom(0));
        verify(region, never()).getType(anyInt(), anyInt(), anyInt());
        verify(region, never()).createEntity(any(), any());
    }

    @Test
    void testOneFishermanPerChunk() {
        settings.setFisherman(100);
        MangroveChestBoat boat = mock(MangroveChestBoat.class);
        Villager villager = mock(Villager.class);
        when(region.createEntity(any(), eq(MangroveChestBoat.class))).thenReturn(boat);
        when(region.createEntity(any(), eq(Villager.class))).thenReturn(villager);
        when(region.getType(anyInt(), anyInt(), anyInt())).thenReturn(Material.WATER);
        populate(new FixedRandom(0));
        verify(region).addEntity(boat);
        verify(region).addEntity(villager);
        verify(boat).addPassenger(villager);
        verify(villager).setVillagerType(Villager.Type.SWAMP);
        verify(boat).setLootTable(any());
    }

    @Test
    void testFishermanLoot() {
        settings.setFisherman(100);
        Set<NamespacedKey> loot = new HashSet<>();
        MangroveChestBoat boat = stub(MangroveChestBoat.class);
        doAnswer(i -> loot.add(i.getArgument(0, LootTable.class).getKey())).when(boat)
                .setLootTable(any());
        Villager villager = stub(Villager.class);
        LimitedRegion oneBlock = stub(LimitedRegion.class);
        when(oneBlock.isInRegion(16, SEA_HEIGHT, -16)).thenReturn(true);
        when(oneBlock.getType(16, SEA_HEIGHT, -16)).thenReturn(Material.WATER);
        when(oneBlock.createEntity(any(), eq(MangroveChestBoat.class))).thenReturn(boat);
        when(oneBlock.createEntity(any(), eq(Villager.class))).thenReturn(villager);
        PoseidonBlockPop pop = new PoseidonBlockPop(addon);
        // The rarest loot has a chance of 5%
        for (int i = 0; i < 500; i++) {
            pop.populate(worldInfo, new FixedRandom(0), 1, -1, oneBlock);
        }
        assertEquals(Set.of(LootTables.FISHING_FISH.getKey(), LootTables.FISHING_JUNK.getKey(),
                LootTables.FISHING_TREASURE.getKey()), loot);
    }

    @Test
    void testNoTreesAtZeroDensity() {
        settings.setIslandTrees(0);
        settings.setTreeTypes(Map.of(TreeType.BIRCH, 5D));
        PoseidonBlockPop pop = new PoseidonBlockPop(addon);
        for (int i = 0; i < 5000; i++) {
            assertNull(pop.getRandomTree());
        }
    }

    @Test
    void testGetRandomTreeNoTypes() {
        assertNull(new PoseidonBlockPop(addon).getRandomTree());
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0D, -1D })
    void testGetRandomTreeIgnoresTypesWithoutAChance(double chance) {
        settings.setTreeTypes(Map.of(TreeType.BIRCH, chance, TreeType.JUNGLE, 1D));
        PoseidonBlockPop pop = new PoseidonBlockPop(addon);
        for (int i = 0; i < 100; i++) {
            assertEquals(TreeType.JUNGLE, pop.getRandomTree());
        }
    }

    /**
     * YAML can hold anything, whatever the type of the map says
     */
    @Test
    @SuppressWarnings({ "unchecked", "rawtypes" })
    void testTreeChancesFromYaml() {
        Map raw = new HashMap<>(Map.of(TreeType.BIRCH, 5));
        settings.setTreeTypes(raw);
        assertEquals(TreeType.BIRCH, new PoseidonBlockPop(addon).getRandomTree());
        raw.put(TreeType.BIRCH, "lots");
        assertThrows(IllegalArgumentException.class, () -> new PoseidonBlockPop(addon));
    }
}
