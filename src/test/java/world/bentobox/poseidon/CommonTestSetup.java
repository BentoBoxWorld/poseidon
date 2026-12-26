package world.bentobox.poseidon;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.managers.IslandsManager;

/**
 * Common items for testing. Provides a mock server, a mock BentoBox and a mock Poseidon addon that has real
 * {@link Settings}. The addon's world is {@link #world} and no other world belongs to it.
 */
public abstract class CommonTestSetup {

    @Mock
    protected BentoBox plugin;
    @Mock
    protected Poseidon addon;
    @Mock
    protected IslandsManager im;
    @Mock
    protected World world;
    @Mock
    protected World otherWorld;
    @Mock
    protected Player player;

    protected Settings settings;
    protected ServerMock server;
    private AutoCloseable mocks;

    @BeforeEach
    public void setUp() throws Exception {
        server = MockBukkit.mock();
        mocks = MockitoAnnotations.openMocks(this);

        setBentoBox(plugin);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getName()).thenReturn("BentoBox");
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        User.setPlugin(plugin);

        settings = new Settings();
        when(addon.getSettings()).thenReturn(settings);
        when(addon.getPlugin()).thenReturn(plugin);
        when(addon.getIslands()).thenReturn(im);
        when(addon.inWorld(any(World.class))).thenAnswer(i -> i.getArgument(0) == world);
        when(addon.inWorld(any(Location.class)))
                .thenAnswer(i -> i.getArgument(0, Location.class).getWorld() == world);

        when(world.getEnvironment()).thenReturn(Environment.NORMAL);

        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("tastybento");
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(i -> new Location(player.getWorld(), 0, 50, 0));
    }

    @AfterEach
    public void tearDown() throws Exception {
        User.clearUsers();
        setBentoBox(null);
        mocks.close();
        MockBukkit.unmock();
    }

    private static void setBentoBox(BentoBox instance) throws ReflectiveOperationException {
        Field field = BentoBox.class.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, instance);
    }

    /**
     * @return a mock that does not remember its calls, for things that are called very often
     */
    protected static <T> T stub(Class<T> type) {
        return mock(type, Mockito.withSettings().stubOnly());
    }
}
