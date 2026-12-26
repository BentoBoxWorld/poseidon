package world.bentobox.poseidon.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bukkit.World.Environment;
import org.bukkit.block.Biome;
import org.bukkit.generator.WorldInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import world.bentobox.poseidon.CommonTestSetup;

class PoseidonBiomeProviderTest extends CommonTestSetup {

    @Mock
    private WorldInfo worldInfo;
    private PoseidonBiomeProvider provider;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        settings.setSeaHeight(62);
        settings.setDefaultSeaBiome(Biome.COLD_OCEAN);
        settings.setDefaultAirBiome(Biome.DESERT);
        settings.setDefaultNetherBiome(Biome.CRIMSON_FOREST);
        settings.setDefaultEndBiome(Biome.END_BARRENS);
        provider = new PoseidonBiomeProvider(addon);
    }

    @Test
    void testOverworldChangesAboveTheSea() {
        when(worldInfo.getEnvironment()).thenReturn(Environment.NORMAL);
        assertEquals(Biome.COLD_OCEAN, provider.getBiome(worldInfo, 0, 62, 0));
        assertEquals(Biome.DESERT, provider.getBiome(worldInfo, 0, 63, 0));
        assertEquals(List.of(Biome.COLD_OCEAN), provider.getBiomes(worldInfo));
    }

    @Test
    void testNether() {
        when(worldInfo.getEnvironment()).thenReturn(Environment.NETHER);
        assertEquals(Biome.CRIMSON_FOREST, provider.getBiome(worldInfo, 0, 100, 0));
        assertEquals(List.of(Biome.CRIMSON_FOREST), provider.getBiomes(worldInfo));
    }

    @Test
    void testEnd() {
        when(worldInfo.getEnvironment()).thenReturn(Environment.THE_END);
        assertEquals(Biome.END_BARRENS, provider.getBiome(worldInfo, 0, 100, 0));
        assertEquals(List.of(Biome.END_BARRENS), provider.getBiomes(worldInfo));
    }
}
