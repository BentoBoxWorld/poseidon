package world.bentobox.poseidon.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.World.Environment;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import world.bentobox.poseidon.CommonTestSetup;

class NetherMobsTest extends CommonTestSetup {

    private final List<ItemStack> drops = new ArrayList<>();
    private EntityDeathEvent event;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        ElderGuardian guardian = mock(ElderGuardian.class);
        when(guardian.getWorld()).thenReturn(world);
        event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(guardian);
        when(event.getEntityType()).thenReturn(EntityType.ELDER_GUARDIAN);
        when(event.getDrops()).thenReturn(drops);
        when(event.getDamageSource()).thenReturn(mock(DamageSource.class));
    }

    @Test
    void testNoExtraDropsWithoutAPlayer() {
        when(world.getEnvironment()).thenReturn(Environment.NETHER);
        new NetherMobs(addon).onMobDeath(event);
        assertEquals(List.of(), drops);
    }

    @Test
    void testNoExtraDropsInTheOverworld() {
        new NetherMobs(addon).onMobDeath(event);
        assertEquals(List.of(), drops);
    }
}
