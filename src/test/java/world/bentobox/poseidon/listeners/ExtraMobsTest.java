package world.bentobox.poseidon.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

import world.bentobox.poseidon.CommonTestSetup;

class ExtraMobsTest extends CommonTestSetup {

    @Mock
    private Block playerBlock;
    @Mock
    private Block spawnBlock;
    @Mock
    private Block aboveSpawnBlock;
    private Location location;
    private ExtraMobs extraMobs;

    /**
     * Sets up a night time swim, which is when a mob is spawned
     */
    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setSeaHeight(62);
        settings.setSeaFloor(0);
        // Looks along the Z axis
        location = new Location(world, 100, 40, 100, 0, 0);
        doReturn(location).when(player).getLocation();
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(world.getDifficulty()).thenReturn(Difficulty.NORMAL);
        when(world.getTime()).thenReturn(18000L);
        when(world.getBlockAt(any(Location.class)))
                .thenAnswer(i -> i.getArgument(0, Location.class).getBlockZ() == 100 ? playerBlock : spawnBlock);
        when(playerBlock.getType()).thenReturn(Material.WATER);
        when(spawnBlock.getType()).thenReturn(Material.WATER);
        when(spawnBlock.getRelative(BlockFace.UP)).thenReturn(aboveSpawnBlock);
        when(aboveSpawnBlock.getType()).thenReturn(Material.WATER);
        extraMobs = new ExtraMobs(addon);
    }

    private void move() {
        extraMobs.onPlayerMove(new PlayerMoveEvent(player, location, location));
    }

    private void moveAndExpectNothing() {
        move();
        verify(world, never()).spawnEntity(any(), any());
    }

    private void nearby(Class<? extends Entity> type, int number) {
        Entity entity = mock(type);
        when(world.getNearbyEntities(any(Location.class), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Collections.nCopies(number, entity));
    }

    @Test
    void testSpawnsBehindThePlayerOnlyOnce() {
        move();
        move();
        ArgumentCaptor<Location> spawn = ArgumentCaptor.forClass(Location.class);
        verify(world).spawnEntity(spawn.capture(), eq(EntityType.DROWNED));
        assertEquals(76D, spawn.getValue().getZ(), 0.001);
        assertEquals(40D, spawn.getValue().getY(), 0.001);
    }

    @Test
    void testNotInCreative() {
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        moveAndExpectNothing();
    }

    @Test
    void testNotOnPeaceful() {
        when(world.getDifficulty()).thenReturn(Difficulty.PEACEFUL);
        moveAndExpectNothing();
    }

    @Test
    void testNotOutOfWater() {
        when(playerBlock.getType()).thenReturn(Material.AIR);
        moveAndExpectNothing();
    }

    @ParameterizedTest
    @ValueSource(ints = { 62, 0 })
    void testNotOutsideTheSea(int y) {
        location.setY(y);
        moveAndExpectNothing();
    }

    @ParameterizedTest
    @ValueSource(longs = { 12999, 23001 })
    void testNotInTheDay(long time) {
        when(world.getTime()).thenReturn(time);
        moveAndExpectNothing();
    }

    @ParameterizedTest
    @CsvSource({ "EASY, 1", "NORMAL, 4", "HARD, 6" })
    void testMonsterLimit(Difficulty difficulty, int limit) {
        when(world.getDifficulty()).thenReturn(difficulty);
        nearby(Zombie.class, limit + 1);
        moveAndExpectNothing();
        nearby(Zombie.class, limit);
        move();
        verify(world).spawnEntity(any(), any());
    }

    @Test
    void testAnimalsDoNotCount() {
        nearby(Cow.class, 50);
        move();
        verify(world).spawnEntity(any(), any());
    }

    @Test
    void testSpawnNeedsDeepDarkWater() {
        when(spawnBlock.getType()).thenReturn(Material.SAND);
        moveAndExpectNothing();
        when(spawnBlock.getType()).thenReturn(Material.WATER);
        when(aboveSpawnBlock.getType()).thenReturn(Material.AIR);
        moveAndExpectNothing();
        when(aboveSpawnBlock.getType()).thenReturn(Material.WATER);
        when(spawnBlock.getLightLevel()).thenReturn((byte) 1);
        moveAndExpectNothing();
    }
}
