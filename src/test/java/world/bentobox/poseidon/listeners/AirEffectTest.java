package world.bentobox.poseidon.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import world.bentobox.bentobox.api.user.User;
import world.bentobox.poseidon.CommonTestSetup;
import world.bentobox.poseidon.listeners.AirEffect.WaterBlock;

class AirEffectTest extends CommonTestSetup {

    @Mock
    private Block feet;
    @Mock
    private Block head;
    private AirEffect airEffect;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setAirGracePeriod(3);
        settings.setAirEffectDamage(2);
        settings.setIngoreChance(0);
        when(world.getBlockAt(any(Location.class))).thenReturn(feet);
        when(feet.getRelative(BlockFace.UP)).thenReturn(head);
        blocks(Material.AIR, Material.AIR);
        when(player.getMaximumAir()).thenReturn(300);
        airEffect = new AirEffect(addon);
    }

    private void blocks(Material atHead, Material atFeet) {
        when(head.getType()).thenReturn(atHead);
        when(feet.getType()).thenReturn(atFeet);
    }

    private void dryFor(int seconds) {
        airEffect.getDryPlayers().put(player, System.currentTimeMillis() - seconds * 1000L);
    }

    private boolean isDry() {
        return airEffect.getDryPlayers().containsKey(player);
    }

    // isInWater

    @ParameterizedTest
    @CsvSource({ "AIR, AIR, NONE", "WATER, AIR, TOP", "AIR, WATER, BOTTOM", "WATER, WATER, BOTH",
            "BUBBLE_COLUMN, SEAGRASS, BOTH", "TALL_SEAGRASS, KELP, BOTH", "AIR, CAULDRON, NONE" })
    void testIsInWater(Material atHead, Material atFeet, WaterBlock expected) {
        blocks(atHead, atFeet);
        assertEquals(expected, airEffect.isInWater(player));
    }

    @ParameterizedTest
    @CsvSource({ "true, BOTTOM", "false, NONE" })
    void testWaterlogged(boolean waterlogged, WaterBlock expected) {
        Waterlogged data = mock(Waterlogged.class);
        when(data.isWaterlogged()).thenReturn(waterlogged);
        blocks(Material.AIR, Material.OAK_STAIRS);
        when(feet.getBlockData()).thenReturn(data);
        assertEquals(expected, airEffect.isInWater(player));
    }

    @ParameterizedTest
    @CsvSource({ "0, NONE", "1, BOTTOM" })
    void testCauldron(int level, WaterBlock expected) {
        Levelled data = mock(Levelled.class);
        when(data.getLevel()).thenReturn(level);
        blocks(Material.AIR, Material.CAULDRON);
        when(feet.getBlockData()).thenReturn(data);
        assertEquals(expected, airEffect.isInWater(player));
    }

    @ParameterizedTest
    @CsvSource({ "WATER, AIR, NONE", "AIR, WATER, BOTH" })
    void testSwimmingOnlyChecksTheFeet(Material atHead, Material atFeet, WaterBlock expected) {
        when(player.isSwimming()).thenReturn(true);
        blocks(atHead, atFeet);
        assertEquals(expected, airEffect.isInWater(player));
    }

    @Test
    void testWaterBreathingIsSafe() {
        when(player.hasPotionEffect(PotionEffectType.WATER_BREATHING)).thenReturn(true);
        assertEquals(WaterBlock.BOTH, airEffect.isInWater(player));
    }

    @Test
    void testGoingHomeIsSafe() {
        when(im.isGoingHome(any())).thenReturn(true);
        assertEquals(WaterBlock.BOTH, airEffect.isInWater(player));
    }

    @Test
    void testIsInWaterInAnotherWorld() {
        when(player.getWorld()).thenReturn(otherWorld);
        assertThrows(IllegalStateException.class, () -> airEffect.isInWater(player));
    }

    // The task that runs every second

    @Test
    void testDryPlayerIsDamaged() {
        dryFor(5);
        server.getScheduler().performTicks(20);
        verify(player).setRemainingAir(0);
        ArgumentCaptor<DamageSource> source = ArgumentCaptor.forClass(DamageSource.class);
        verify(player).damage(eq(2D), source.capture());
        assertEquals(DamageType.DRY_OUT, source.getValue().getDamageType());
    }

    @Test
    void testGracePeriod() {
        dryFor(0);
        server.getScheduler().performTicks(20);
        verify(player, never()).damage(anyDouble(), any(DamageSource.class));
        assertTrue(isDry());
    }

    @Test
    void testWetPlayerIsNotDamaged() {
        dryFor(5);
        blocks(Material.WATER, Material.WATER);
        server.getScheduler().performTicks(20);
        verify(player, never()).damage(anyDouble(), any(DamageSource.class));
        assertFalse(isDry());
    }

    @Test
    void testCancel() {
        dryFor(5);
        airEffect.cancel();
        server.getScheduler().performTicks(40);
        verify(player, never()).damage(anyDouble(), any(DamageSource.class));
    }

    // Moving

    private void move() {
        Location l = player.getLocation();
        airEffect.onPlayerMove(new PlayerMoveEvent(player, l, l));
    }

    @Test
    void testMoveUnderwater() {
        blocks(Material.WATER, Material.WATER);
        move();
        verify(player).setRemainingAir(300);
        ArgumentCaptor<PotionEffect> effect = ArgumentCaptor.forClass(PotionEffect.class);
        verify(player).addPotionEffect(effect.capture());
        assertEquals(PotionEffectType.NIGHT_VISION, effect.getValue().getType());
        assertFalse(isDry());
    }

    @Test
    void testMoveInShallowWater() {
        blocks(Material.AIR, Material.WATER);
        move();
        verify(player).removePotionEffect(PotionEffectType.NIGHT_VISION);
        assertFalse(isDry());
    }

    @Test
    void testMoveInAirKeepsTheFirstTime() {
        move();
        assertTrue(isDry());
        dryFor(5);
        long first = airEffect.getDryPlayers().get(player);
        move();
        assertEquals(first, airEffect.getDryPlayers().get(player));
    }

    @Test
    void testMoveInAnotherWorld() {
        when(player.getWorld()).thenReturn(otherWorld);
        move();
        assertFalse(isDry());
        verify(player, never()).removePotionEffect(any());
    }

    // Drinking

    private void drink(Material type, PotionType potion) {
        ItemStack item = mock(ItemStack.class);
        PotionMeta meta = mock(PotionMeta.class);
        when(item.getType()).thenReturn(type);
        when(item.getItemMeta()).thenReturn(meta);
        when(meta.getBasePotionType()).thenReturn(potion);
        PlayerItemConsumeEvent e = mock(PlayerItemConsumeEvent.class);
        when(e.getPlayer()).thenReturn(player);
        when(e.getItem()).thenReturn(item);
        airEffect.onPlayerDrinkWater(e);
    }

    @Test
    void testDrinkWater() {
        settings.setWaterEffectTime(30);
        dryFor(1);
        drink(Material.POTION, PotionType.WATER);
        ArgumentCaptor<PotionEffect> effect = ArgumentCaptor.forClass(PotionEffect.class);
        verify(player).addPotionEffect(effect.capture());
        assertEquals(PotionEffectType.WATER_BREATHING, effect.getValue().getType());
        assertEquals(600, effect.getValue().getDuration());
        assertFalse(isDry());
    }

    @Test
    void testDrinkSomethingElse() {
        dryFor(1);
        drink(Material.POTION, PotionType.STRENGTH);
        drink(Material.MILK_BUCKET, null);
        verify(player, never()).addPotionEffect(any());
        assertTrue(isDry());
    }

    @Test
    void testDrinkUnderwaterOrElsewhere() {
        blocks(Material.WATER, Material.WATER);
        drink(Material.POTION, PotionType.WATER);
        when(player.getWorld()).thenReturn(otherWorld);
        drink(Material.POTION, PotionType.WATER);
        verify(player, never()).addPotionEffect(any());
    }

    // Death and changing worlds

    @Test
    void testDeathClearsPlayer() {
        dryFor(1);
        PlayerDeathEvent e = mock(PlayerDeathEvent.class);
        when(e.getEntity()).thenReturn(player);
        airEffect.onPlayerDeath(e);
        server.getScheduler().performOneTick();
        assertFalse(isDry());
    }

    @Test
    void testLeavingPoseidon() {
        dryFor(1);
        when(player.getWorld()).thenReturn(otherWorld);
        airEffect.onWorldChange(new PlayerChangedWorldEvent(player, world));
        assertFalse(isDry());
        verify(player).removePotionEffect(PotionEffectType.NIGHT_VISION);
    }

    @Test
    void testOtherWorldChanges() {
        dryFor(1);
        // Between two Poseidon worlds, then into Poseidon
        airEffect.onWorldChange(new PlayerChangedWorldEvent(player, world));
        airEffect.onWorldChange(new PlayerChangedWorldEvent(player, otherWorld));
        assertTrue(isDry());
        verify(player, never()).removePotionEffect(any());
    }

    // Water mobs

    private boolean isTargetCancelled(EntityType type, LivingEntity target) {
        World mobWorld = player.getWorld();
        Entity mob = mock(Entity.class);
        when(mob.getWorld()).thenReturn(mobWorld);
        when(mob.getType()).thenReturn(type);
        EntityTargetLivingEntityEvent e = new EntityTargetLivingEntityEvent(mob,
                target, null);
        airEffect.onDrowned(e);
        return e.isCancelled();
    }

    @ParameterizedTest
    @EnumSource(value = EntityType.class, names = { "DROWNED", "GUARDIAN", "ELDER_GUARDIAN" })
    void testWaterMobsIgnorePlayers(EntityType type) {
        assertFalse(isTargetCancelled(type, player));
        settings.setIngoreChance(100);
        assertTrue(isTargetCancelled(type, player));
        assertFalse(isTargetCancelled(type, mock(Cow.class)));
        assertFalse(isTargetCancelled(EntityType.ZOMBIE, player));
        when(player.getWorld()).thenReturn(otherWorld);
        assertFalse(isTargetCancelled(type, player));
    }

    // Drowning

    private void damage(Entity entity, DamageType type) {
        DamageSource source = mock(DamageSource.class);
        when(source.getDamageType()).thenReturn(type);
        EntityDamageEvent e = mock(EntityDamageEvent.class);
        when(e.getDamageSource()).thenReturn(source);
        when(e.getEntity()).thenReturn(entity);
        airEffect.onDrowning(e);
    }

    @Test
    void testDrowningWarning() {
        User user = mock(User.class);
        try (MockedStatic<User> mockedUser = mockStatic(User.class)) {
            mockedUser.when(() -> User.getInstance(any(Player.class))).thenReturn(user);
            damage(player, DamageType.LAVA);
            damage(mock(Cow.class), DamageType.DROWN);
            verify(user, never()).sendMessage(any());
            damage(player, DamageType.DROWN);
            verify(user).sendMessage("poseidon.warning");
            when(player.getWorld()).thenReturn(otherWorld);
            damage(player, DamageType.DROWN);
            verify(user).sendMessage("poseidon.warning");
        }
        verify(player, never()).setRemainingAir(anyInt());
    }
}
