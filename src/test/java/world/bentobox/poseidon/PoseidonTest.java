package world.bentobox.poseidon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.WorldCreator;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import world.bentobox.bentobox.api.addons.Addon.State;
import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.configuration.Config;
import world.bentobox.bentobox.database.AbstractDatabaseHandler;
import world.bentobox.bentobox.database.DatabaseSetup;
import world.bentobox.bentobox.lists.Flags;
import world.bentobox.bentobox.managers.AddonsManager;
import world.bentobox.bentobox.managers.CommandsManager;
import world.bentobox.bentobox.managers.FlagsManager;
import world.bentobox.bentobox.managers.IslandWorldManager;
import world.bentobox.poseidon.generator.ChunkGeneratorWorld;
import world.bentobox.poseidon.generator.PoseidonBiomeProvider;
import world.bentobox.poseidon.listeners.AirEffect;
import world.bentobox.poseidon.listeners.ExtraMobs;
import world.bentobox.poseidon.listeners.FishingBoatListener;
import world.bentobox.poseidon.listeners.NetherMobs;

/**
 * Tests the addon with the config.yml that it ships with.
 */
class PoseidonTest extends CommonTestSetup {

    private static MockedStatic<DatabaseSetup> mockedDatabaseSetup;

    @TempDir
    private Path tempDir;
    @Mock
    private AddonsManager am;
    @Mock
    private IslandWorldManager iwm;
    @Mock
    private BukkitScheduler scheduler;

    private Poseidon poseidon;
    private MockedStatic<Bukkit> mockedBukkit;
    /** Every world that was created, with its creator */
    private final Map<String, WorldCreator> creators = new HashMap<>();
    private final Map<String, World> worlds = new HashMap<>();

    /**
     * The commands make databases. BentoBox looks up which type to use only once, when its class is loaded.
     */
    @BeforeAll
    @SuppressWarnings("unchecked")
    static void setUpDatabase() throws Exception {
        AbstractDatabaseHandler<Object> handler = mock(AbstractDatabaseHandler.class);
        when(handler.saveObject(any())).thenReturn(CompletableFuture.completedFuture(true));
        DatabaseSetup setup = mock(DatabaseSetup.class);
        when(setup.getHandler(any())).thenReturn(handler);
        mockedDatabaseSetup = mockStatic(DatabaseSetup.class);
        mockedDatabaseSetup.when(DatabaseSetup::getDatabase).thenReturn(setup);
    }

    @AfterAll
    static void tearDownDatabase() {
        mockedDatabaseSetup.close();
    }

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        // Settings are saved straight away when BentoBox is not enabled, instead of by a task
        when(plugin.isEnabled()).thenReturn(false);
        when(plugin.getAddonsManager()).thenReturn(am);
        when(plugin.getCommandsManager()).thenReturn(mock(CommandsManager.class));
        when(plugin.getIWM()).thenReturn(iwm);
        when(plugin.getFlagsManager()).thenReturn(mock(FlagsManager.class));
        when(plugin.getIslands()).thenReturn(im);
        world.bentobox.bentobox.Settings bentoBoxSettings = mock(world.bentobox.bentobox.Settings.class);
        when(plugin.getSettings()).thenReturn(bentoBoxSettings);
        when(plugin.getDataFolder()).thenReturn(tempDir.toFile());

        mockedBukkit = mockStatic(Bukkit.class, CALLS_REAL_METHODS);
        mockedBukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        mockedBukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        mockedBukkit.when(Bukkit::getWorldContainer).thenReturn(tempDir.resolve("worlds").toFile());
        mockedBukkit.when(() -> Bukkit.createWorld(any())).thenAnswer(i -> {
            WorldCreator wc = i.getArgument(0);
            World w = mock(World.class);
            when(w.getEnvironment()).thenReturn(wc.environment());
            creators.put(wc.name(), wc);
            worlds.put(wc.name(), w);
            return w;
        });

        File jar = tempDir.resolve("addon.jar").toFile();
        try (JarOutputStream out = new JarOutputStream(new FileOutputStream(jar))) {
            out.putNextEntry(new JarEntry("config.yml"));
            Files.copy(Path.of("src/main/resources/config.yml"), out);
            out.closeEntry();
        }
        poseidon = new Poseidon();
        poseidon.setDataFolder(tempDir.resolve("addons/Poseidon").toFile());
        poseidon.setFile(jar);
        poseidon.setDescription(new AddonDescription.Builder("main", "Poseidon", "1.0").build());
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        mockedBukkit.close();
        super.tearDown();
    }

    @Test
    void testUsesNewChunkGeneration() {
        assertTrue(poseidon.isUsesNewChunkGeneration());
    }

    @Test
    void testBeforeOnLoad() {
        assertThrows(NullPointerException.class, poseidon::getSettings);
        assertNull(poseidon.getBiomeProvider());
        poseidon.onEnable();
        poseidon.saveWorldSettings();
        verify(am, never()).registerListener(any(), any());
    }

    @Test
    void testOnLoad() {
        poseidon.onLoad();
        assertTrue(Files.exists(tempDir.resolve("addons/Poseidon/config.yml")));
        assertEquals("poseidon_world", poseidon.getSettings().getWorldName());
        assertSame(poseidon.getSettings(), poseidon.getWorldSettings());
        assertInstanceOf(PoseidonBiomeProvider.class, poseidon.getBiomeProvider());
        assertInstanceOf(ChunkGeneratorWorld.class, poseidon.getDefaultWorldGenerator("", ""));
        assertTrue(poseidon.getPlayerCommand().orElseThrow().getSubCommand("about").isPresent());
        assertTrue(poseidon.getAdminCommand().isPresent());
    }

    @Test
    void testOnLoadWithUnreadableSettings() {
        try (MockedConstruction<Config> config = mockConstruction(Config.class)) {
            // The mock config loads nothing
            Poseidon broken = new Poseidon();
            broken.setDataFolder(poseidon.getDataFolder());
            broken.setFile(poseidon.getFile());
            broken.setDescription(poseidon.getDescription());
            broken.setState(State.LOADED);
            broken.onLoad();
            assertEquals(State.DISABLED, broken.getState());
            assertTrue(broken.getPlayerCommand().isEmpty());
            verify(plugin).logError(contains("could not load"));
        }
    }

    @Test
    void testOnReload() {
        poseidon.onReload();
        assertNotNull(poseidon.getSettings());
        verify(plugin).log(contains("Reloaded Poseidon settings"));
        verify(plugin, never()).logError(anyString());
    }

    @Test
    void testOnEnableRegistersListeners() {
        poseidon.onLoad();
        poseidon.createWorlds();
        Map<World, Settings> worldSettings = new HashMap<>();
        when(iwm.inWorld(any(World.class))).thenReturn(true);
        when(iwm.getWorldSettings(any()))
                .thenAnswer(i -> worldSettings.computeIfAbsent(i.getArgument(0), w -> new Settings()));
        // Some of the commands registered listeners already
        clearInvocations(am);
        poseidon.onEnable();

        ArgumentCaptor<Listener> listeners = ArgumentCaptor.forClass(Listener.class);
        verify(am, times(4)).registerListener(any(), listeners.capture());
        assertEquals(List.of(NetherMobs.class, AirEffect.class, ExtraMobs.class, FishingBoatListener.class),
                listeners.getAllValues().stream().map(Object::getClass).toList());
        // Boats are allowed in all three worlds
        assertEquals(Set.copyOf(worlds.values()), worldSettings.keySet());
        worldSettings.values().forEach(s -> assertEquals(true, s.getWorldFlags().get(Flags.BOAT.getID())));
        poseidon.onDisable();
    }

    @Test
    void testCreateWorlds() {
        poseidon.onLoad();
        poseidon.getSettings().setNetherIslands(true);
        poseidon.getSettings().setEndIslands(true);
        clearInvocations(scheduler);
        poseidon.createWorlds();

        assertEquals(Environment.NORMAL, creators.get("poseidon_world").environment());
        assertEquals(Environment.NETHER, creators.get("poseidon_world_nether").environment());
        assertEquals(Environment.THE_END, creators.get("poseidon_world_the_end").environment());
        assertSame(worlds.get("poseidon_world"), poseidon.getOverWorld());
        assertSame(worlds.get("poseidon_world_nether"), poseidon.getNetherWorld());
        assertSame(worlds.get("poseidon_world_the_end"), poseidon.getEndWorld());
        creators.values().forEach(wc -> assertInstanceOf(ChunkGeneratorWorld.class, wc.generator()));
        verify(plugin, times(3)).log(contains("Creating the sea kingdom"));
        // The pregenerator has been started
        verify(scheduler).runTaskTimerAsynchronously(any(), any(Runnable.class), anyLong(), anyLong());
    }

    @Test
    void testCreateWorldsVanillaNetherAndEnd() {
        poseidon.onLoad();
        poseidon.getSettings().setNetherIslands(false);
        poseidon.getSettings().setEndIslands(false);
        poseidon.createWorlds();

        assertNotNull(creators.get("poseidon_world").generator());
        assertNull(creators.get("poseidon_world_nether").generator());
        assertNull(creators.get("poseidon_world_the_end").generator());
    }

    @Test
    void testCreateWorldsOverworldOnly() {
        poseidon.onLoad();
        poseidon.getSettings().setNetherGenerate(false);
        poseidon.getSettings().setEndGenerate(false);
        poseidon.createWorlds();

        assertEquals(Set.of("poseidon_world"), worlds.keySet());
        assertNull(poseidon.getNetherWorld());
        assertNull(poseidon.getEndWorld());
        clearInvocations(am);
        poseidon.onEnable();
        verify(am, times(4)).registerListener(any(), any());
    }

    @Test
    void testCreateWorldsWithAnotherGenerator() {
        poseidon.onLoad();
        poseidon.getSettings().setUseOwnGenerator(true);
        poseidon.createWorlds();
        assertEquals(3, creators.size());
        creators.values().forEach(wc -> assertNull(wc.generator()));
    }

    @Test
    void testCreateWorldsThatExistIsQuiet() throws Exception {
        for (String name : List.of("poseidon_world", "poseidon_world_nether", "poseidon_world_the_end")) {
            Files.createDirectories(tempDir.resolve("worlds").resolve(name));
        }
        poseidon.onLoad();
        poseidon.createWorlds();
        verify(plugin, never()).log(contains("Creating the sea kingdom"));
    }

    @Test
    void testSpawnLimits() {
        poseidon.onLoad();
        Settings s = poseidon.getSettings();
        s.setSpawnLimitMonsters(1);
        s.setSpawnLimitAmbient(2);
        s.setSpawnLimitAnimals(3);
        s.setSpawnLimitWaterAnimals(4);
        s.setTicksPerAnimalSpawns(5);
        s.setTicksPerMonsterSpawns(6);
        poseidon.createWorlds();
        World w = poseidon.getOverWorld();
        verify(w).setSpawnLimit(SpawnCategory.MONSTER, 1);
        verify(w).setSpawnLimit(SpawnCategory.AMBIENT, 2);
        verify(w).setSpawnLimit(SpawnCategory.ANIMAL, 3);
        verify(w).setSpawnLimit(SpawnCategory.WATER_ANIMAL, 4);
        verify(w).setTicksPerSpawns(SpawnCategory.ANIMAL, 5);
        verify(w).setTicksPerSpawns(SpawnCategory.MONSTER, 6);
    }

    @Test
    void testSpawnLimitsNotSet() {
        poseidon.onLoad();
        Settings s = poseidon.getSettings();
        s.setSpawnLimitMonsters(-1);
        s.setSpawnLimitAmbient(-1);
        s.setSpawnLimitAnimals(-1);
        s.setSpawnLimitWaterAnimals(-1);
        s.setTicksPerAnimalSpawns(-1);
        s.setTicksPerMonsterSpawns(-1);
        poseidon.createWorlds();
        verify(poseidon.getOverWorld(), never()).setSpawnLimit(any(), anyInt());
        verify(poseidon.getOverWorld(), never()).setTicksPerSpawns(any(), anyInt());
    }

    @Test
    void testAllLoadedSavesSettings() throws Exception {
        poseidon.onLoad();
        poseidon.getSettings().setFriendlyName("Atlantis");
        poseidon.allLoaded();
        assertTrue(Files.readString(tempDir.resolve("addons/Poseidon/config.yml")).contains("Atlantis"));
        verify(plugin, never()).logError(anyString());
    }
}
