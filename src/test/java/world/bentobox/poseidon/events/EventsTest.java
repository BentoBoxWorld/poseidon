package world.bentobox.poseidon.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.poseidon.CommonTestSetup;
import world.bentobox.poseidon.events.EntityDamageByAcidEvent.Acid;

class EventsTest extends CommonTestSetup {

    private final Island island = mock(Island.class);

    @Test
    void testAcidEvent() {
        AcidEvent e = new AcidEvent(player, 5D, 2D, List.of(PotionEffectType.POISON));
        assertSame(player, e.getPlayer());
        assertEquals(5D, e.getTotalDamage());
        assertEquals(2D, e.getProtection());
        assertEquals(List.of(PotionEffectType.POISON), e.getPotionEffects());
        assertFalse(e.isCancelled());
        assertSame(AcidEvent.getHandlerList(), e.getHandlers());

        Player other = mock(Player.class);
        e.setPlayer(other);
        e.setTotalDamage(8D);
        e.setPotionEffects(List.of());
        e.setCancelled(true);
        assertSame(other, e.getPlayer());
        assertEquals(8D, e.getTotalDamage());
        assertEquals(List.of(), e.getPotionEffects());
        assertTrue(e.isCancelled());
    }

    @Test
    void testAcidRainEvent() {
        AcidRainEvent e = new AcidRainEvent(player, 5D, 2D, List.of(PotionEffectType.POISON));
        assertSame(player, e.getPlayer());
        assertEquals(5D, e.getRainDamage());
        assertEquals(2D, e.getProtection());
        assertEquals(List.of(PotionEffectType.POISON), e.getPotionEffects());
        assertFalse(e.isCancelled());
        assertSame(AcidRainEvent.getHandlerList(), e.getHandlers());

        Player other = mock(Player.class);
        e.setPlayer(other);
        e.setRainDamage(8D);
        e.setPotionEffects(List.of());
        e.setCancelled(true);
        assertSame(other, e.getPlayer());
        assertEquals(8D, e.getRainDamage());
        assertEquals(List.of(), e.getPotionEffects());
        assertTrue(e.isCancelled());
    }

    @Test
    void testEntityDamageByAcidEvent() {
        Entity entity = mock(Entity.class);
        EntityDamageByAcidEvent e = new EntityDamageByAcidEvent(island, entity, 5D, Acid.RAIN);
        assertSame(island, e.getIsland());
        assertSame(entity, e.getEntity());
        assertEquals(Acid.RAIN, e.getCause());
        assertEquals(5D, e.getDamage());
        e.setDamage(1D);
        assertEquals(1D, e.getDamage());
    }

    @Test
    void testItemDestroyByAcidEvent() {
        Item item = mock(Item.class);
        ItemDestroyByAcidEvent e = new ItemDestroyByAcidEvent(island, item);
        assertSame(island, e.getIsland());
        assertSame(item, e.getItem());
    }

    @Test
    void testItemFillWithAcidEvent() {
        ItemStack item = mock(ItemStack.class);
        ItemFillWithAcidEvent e = new ItemFillWithAcidEvent(island, player, item);
        assertSame(island, e.getIsland());
        assertSame(player, e.getPlayer());
        assertSame(item, e.getItem());
    }

    @Test
    void testPlayerDrinkAcidEvent() {
        PlayerDrinkAcidEvent e = new PlayerDrinkAcidEvent(island, player);
        assertSame(island, e.getIsland());
        assertSame(player, e.getPlayer());
    }
}
