package world.bentobox.poseidon.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import world.bentobox.bentobox.util.Util;
import world.bentobox.poseidon.CommonTestSetup;

class PregeneratorTest extends CommonTestSetup {

    /** View distance of 1, so 3 x 3 chunks around each island */
    private static final int CHUNKS_PER_ISLAND = 9;

    @Mock
    private BukkitScheduler scheduler;
    @Mock
    private BukkitTask task;
    @Mock
    private World nether;
    @Mock
    private World end;
    private MockedStatic<Bukkit> mockedBukkit;
    private MockedStatic<Util> mockedUtil;
    /** Chunks that were generated in the overworld, in order */
    private final List<String> generated = new ArrayList<>();

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setIslandDistance(64);
        settings.setPreGenContinuous(true);
        Server smallServer = mock(Server.class);
        when(smallServer.getViewDistance()).thenReturn(1);
        mockedBukkit = mockStatic(Bukkit.class, CALLS_REAL_METHODS);
        mockedBukkit.when(Bukkit::getServer).thenReturn(smallServer);
        mockedBukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        mockedBukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of());
        when(scheduler.runTaskTimerAsynchronously(any(), any(Runnable.class), anyLong(), anyLong())).thenReturn(task);
        when(scheduler.runTask(any(), any(Runnable.class))).thenAnswer(i -> {
            i.getArgument(1, Runnable.class).run();
            return task;
        });
        mockedUtil = mockStatic(Util.class);
        mockedUtil.when(() -> Util.isChunkGenerated(any(), anyInt(), anyInt())).thenReturn(false);
        mockedUtil.when(() -> Util.getChunkAtAsync(any(World.class), anyInt(), anyInt())).thenAnswer(i -> {
            if (i.getArgument(0) == world) {
                generated.add(i.getArgument(1) + "," + i.getArgument(2));
            }
            return CompletableFuture.completedFuture(mock(Chunk.class));
        });
    }

    @Override
    @AfterEach
    public void tearDown() throws Exception {
        mockedUtil.close();
        mockedBukkit.close();
        super.tearDown();
    }

    /** Starts the pregenerator and returns what the server runs every tick */
    private Runnable start(Pregenerator pregen, int islands) {
        pregen.start(world, islands);
        ArgumentCaptor<Runnable> tick = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskTimerAsynchronously(eq(plugin), tick.capture(), anyLong(), anyLong());
        return tick.getValue();
    }

    private static void run(Runnable tick, int times) {
        for (int i = 0; i < times; i++) {
            tick.run();
        }
    }

    @Test
    void testGeneratesEveryChunkOnce() {
        when(im.getIslandCount(world)).thenReturn(5L);
        int chunks = (5 + 25) * CHUNKS_PER_ISLAND;
        Runnable tick = start(new Pregenerator(addon), 25);
        run(tick, chunks);
        // The islands do not overlap, so any repeat means that the grid visited a place twice
        assertEquals(chunks, generated.size());
        assertEquals(chunks, new HashSet<>(generated).size());
        verify(task, never()).cancel();
        tick.run();
        verify(task).cancel();
        verify(addon).log("Pregeneration is complete.");
    }

    @Test
    void testGeneratesAroundTheStart() {
        settings.setIslandStartX(160);
        settings.setIslandStartZ(-160);
        run(start(new Pregenerator(addon), 1), CHUNKS_PER_ISLAND);
        assertEquals(Set.of("9,-11", "9,-10", "9,-9", "10,-11", "10,-10", "10,-9", "11,-11", "11,-10", "11,-9"),
                new HashSet<>(generated));
    }

    @Test
    void testGeneratesNetherAndEnd() {
        when(addon.getNetherWorld()).thenReturn(nether);
        when(addon.getEndWorld()).thenReturn(end);
        run(start(new Pregenerator(addon), 1), 1);
        mockedUtil.verify(() -> Util.getChunkAtAsync(eq(nether), anyInt(), anyInt()));
        mockedUtil.verify(() -> Util.getChunkAtAsync(eq(end), anyInt(), anyInt()));
    }

    @Test
    void testSkipsGeneratedChunks() {
        mockedUtil.when(() -> Util.isChunkGenerated(any(), anyInt(), anyInt())).thenReturn(true);
        run(start(new Pregenerator(addon), 1), CHUNKS_PER_ISLAND + 1);
        assertEquals(List.of(), generated);
        verify(task).cancel();
    }

    @Test
    void testWaitsWhilePlayersAreOnline() {
        mockedBukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player));
        run(start(new Pregenerator(addon), 1), 3);
        assertEquals(List.of(), generated);
    }

    @Test
    void testDelayBetweenChunks() {
        Pregenerator pregen = new Pregenerator(addon);
        pregen.setGenerateContinuously(false);
        pregen.setDelayTicks(42);
        Runnable tick = start(pregen, 1);
        run(tick, 3);
        assertEquals(1, generated.size());
        ArgumentCaptor<Runnable> delayed = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(eq(plugin), delayed.capture(), eq(42L));
        delayed.getValue().run();
        tick.run();
        assertEquals(2, generated.size());
    }

    @Test
    void testStartWhileRunning() {
        mockedUtil.when(() -> Util.getChunkAtAsync(any(World.class), anyInt(), anyInt()))
                .thenReturn(new CompletableFuture<Chunk>());
        Pregenerator pregen = new Pregenerator(addon);
        run(start(pregen, 1), 1);
        pregen.start(world, 1);
        verify(addon).log("Pregeneration is already running.");
        verify(scheduler).runTaskTimerAsynchronously(any(), any(Runnable.class), anyLong(), anyLong());
    }

    /**
     * A chunk that fails in any of the worlds is logged and does not stop the rest
     */
    @ParameterizedTest
    @ValueSource(strings = { "overworld", "nether", "end" })
    void testFailureDoesNotStopPregeneration(String failing) {
        when(addon.getNetherWorld()).thenReturn(nether);
        when(addon.getEndWorld()).thenReturn(end);
        World failingWorld = Map.of("overworld", world, "nether", nether, "end", end).get(failing);
        mockedUtil.when(() -> Util.getChunkAtAsync(eq(failingWorld), anyInt(), anyInt()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("disk full")));
        run(start(new Pregenerator(addon), 1), CHUNKS_PER_ISLAND + 1);
        verify(addon, times(CHUNKS_PER_ISLAND)).log(contains("disk full"));
        verify(addon).log("Pregeneration is complete.");
    }

    @Test
    void testStop() {
        Pregenerator pregen = new Pregenerator(addon);
        Runnable tick = start(pregen, 1);
        tick.run();
        pregen.stop();
        tick.run();
        assertEquals(1, generated.size());
        verify(addon).log("Pregeneration stopped.");
        verify(task).cancel();
    }
}
