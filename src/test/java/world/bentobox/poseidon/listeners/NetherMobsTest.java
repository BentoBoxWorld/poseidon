package world.bentobox.poseidon.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.World.Environment;
import org.bukkit.damage.DamageSource;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import world.bentobox.poseidon.CommonTestSetup;

class NetherMobsTest extends CommonTestSetup {

    private final List<ItemStack> drops = new ArrayList<>();
    private EntityDeathEvent event;
    private Entity killer;
    private int looting;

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
        DamageSource source = mock(DamageSource.class);
        when(source.getCausingEntity()).thenAnswer(i -> killer);
        when(event.getDamageSource()).thenReturn(source);
        ItemStack weapon = mock(ItemStack.class);
        when(weapon.getEnchantmentLevel(Enchantment.LOOTING)).thenAnswer(i -> looting);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemInMainHand()).thenReturn(weapon);
        when(player.getInventory()).thenReturn(inventory);
        killer = player;
        when(world.getEnvironment()).thenReturn(Environment.NETHER);
    }

    @Test
    void testNoExtraDropsWithoutAPlayer() {
        killer = null;
        assertEquals(Set.of(0), killMany());
        killer = mock(Zombie.class);
        assertEquals(Set.of(0), killMany());
    }

    @Test
    void testNoExtraDropsInTheOverworld() {
        when(world.getEnvironment()).thenReturn(Environment.NORMAL);
        assertEquals(Set.of(0), killMany());
    }

    @Test
    void testNoExtraDropsInOtherWorlds() {
        when(event.getEntity().getWorld()).thenReturn(otherWorld);
        when(otherWorld.getEnvironment()).thenReturn(Environment.NETHER);
        assertEquals(Set.of(0), killMany());
    }

    @Test
    void testNoExtraDropsFromOtherMobs() {
        when(event.getEntityType()).thenReturn(EntityType.GUARDIAN);
        assertEquals(Set.of(0), killMany());
    }

    @Test
    void testGhastTears() {
        assertEquals(Set.of(0, 1), killMany());
    }

    @Test
    void testLootingGivesMoreGhastTears() {
        looting = 3;
        assertEquals(Set.of(0, 1, 2, 3, 4), killMany());
    }

    /** @return the different numbers of ghast tears that dropped */
    private Set<Integer> killMany() {
        NetherMobs listener = new NetherMobs(addon);
        Set<Integer> amounts = new HashSet<>();
        for (int i = 0; i < 300; i++) {
            drops.clear();
            listener.onMobDeath(event);
            drops.forEach(d -> assertEquals(Material.GHAST_TEAR, d.getType()));
            // Nothing is dropped rather than an empty stack
            drops.forEach(d -> assertTrue(d.getAmount() > 0));
            amounts.add(drops.stream().mapToInt(ItemStack::getAmount).sum());
        }
        return amounts;
    }
}
