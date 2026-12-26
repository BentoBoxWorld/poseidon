package world.bentobox.poseidon.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.entity.boat.MangroveChestBoat;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

import world.bentobox.poseidon.CommonTestSetup;

class FishingBoatListenerTest extends CommonTestSetup {

    @Mock
    private MangroveChestBoat boat;

    private void load(World in) {
        Chunk chunk = mock(Chunk.class);
        when(chunk.getEntities()).thenReturn(new Entity[] { mock(Cow.class), boat });
        new FishingBoatListener(addon).onChunkLoad(new ChunkLoadEvent(in(in, chunk), false));
    }

    private static Chunk in(World world, Chunk chunk) {
        when(chunk.getWorld()).thenReturn(world);
        return chunk;
    }

    @Test
    void testBoatWithVillagerMoves() {
        when(boat.getPassengers()).thenReturn(List.of(mock(Villager.class)));
        load(world);
        ArgumentCaptor<Vector> velocity = ArgumentCaptor.forClass(Vector.class);
        verify(boat).setVelocity(velocity.capture());
        assertEquals(0D, velocity.getValue().getY());
        assertTrue(Math.abs(velocity.getValue().getX()) <= 2);
        assertTrue(Math.abs(velocity.getValue().getZ()) <= 2);
    }

    @Test
    void testBoatWithoutVillagerStays() {
        when(boat.getPassengers()).thenReturn(List.of(mock(Cow.class)));
        load(world);
        verify(boat, never()).setVelocity(any());
    }

    @Test
    void testOtherWorlds() {
        when(boat.getPassengers()).thenReturn(List.of(mock(Villager.class)));
        when(otherWorld.getEnvironment()).thenReturn(Environment.NORMAL);
        load(otherWorld);
        when(world.getEnvironment()).thenReturn(Environment.NETHER);
        load(world);
        verify(boat, never()).setVelocity(any());
    }
}
