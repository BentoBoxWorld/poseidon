package world.bentobox.poseidon.listeners;

import java.util.Random;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import world.bentobox.poseidon.Poseidon;

/**
 * Changes mobs in the nether
 */
public class NetherMobs implements Listener {

    private final Random random = new Random();
    private Poseidon addon;

    public NetherMobs(Poseidon addon) {
        super();
        this.addon = addon;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent e) {
        World w = e.getEntity().getWorld();
        if (addon.inWorld(w) && w.getEnvironment() == Environment.NETHER
                && e.getEntityType() == EntityType.ELDER_GUARDIAN
                && e.getDamageSource().getCausingEntity() instanceof Player p) {
            int looting = p.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.LOOTING);
            // Same as ghasts: up to one, and one more for each level of looting
            int tears = random.nextInt(looting + 2);
            if (tears > 0) {
                e.getDrops().add(new ItemStack(Material.GHAST_TEAR, tears));
            }
        }
    }
}
