package world.bentobox.poseidon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class SettingsTest extends CommonTestSetup {

    private static final int ISLAND_NUMBER = 7;
    private static final Map<String, String> OTHER_GETTER_NAMES = Map.of("setAdminCommand", "AdminCommandAliases",
            "setIslandCommand", "PlayerCommandAliases");

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        world.bentobox.bentobox.Settings bentoBoxSettings = mock(world.bentobox.bentobox.Settings.class);
        when(bentoBoxSettings.getIslandNumber()).thenReturn(ISLAND_NUMBER);
        when(plugin.getSettings()).thenReturn(bentoBoxSettings);
    }

    static Stream<String> setters() {
        return Arrays.stream(Settings.class.getDeclaredMethods()).map(Method::getName)
                .filter(n -> n.startsWith("set")).sorted();
    }

    /**
     * Every setter must change the value its own getter returns, and nothing else.
     */
    @ParameterizedTest
    @MethodSource("setters")
    void testSetterChangesOnlyItsOwnGetter(String setterName) throws ReflectiveOperationException {
        Method setter = Arrays.stream(Settings.class.getDeclaredMethods()).filter(m -> m.getName().equals(setterName))
                .findFirst().orElseThrow();
        String property = OTHER_GETTER_NAMES.getOrDefault(setterName, setterName.substring(3));
        Map<String, Object> expected = readAll();
        assertTrue(expected.containsKey(property), "No getter for " + property);

        Object value = differentValue(setter.getParameterTypes()[0], expected.get(property));
        setter.invoke(settings, value);

        expected.put(property, value);
        assertEquals(expected, readAll());
    }

    private Map<String, Object> readAll() throws ReflectiveOperationException {
        Map<String, Object> values = new TreeMap<>();
        for (Method m : Settings.class.getDeclaredMethods()) {
            if (m.getParameterCount() == 0 && m.getName().matches("(get|is)[A-Z].*")) {
                values.put(m.getName().replaceFirst("^(get|is)", ""), m.invoke(settings));
            }
        }
        return values;
    }

    private Object differentValue(Class<?> type, Object current) {
        if (type == boolean.class) {
            return !(Boolean) current;
        }
        if (type == int.class) {
            return (Integer) current + 11;
        }
        if (type == long.class) {
            return (Long) current + 11L;
        }
        if (type == double.class) {
            return (Double) current + 11D;
        }
        if (type == String.class) {
            return current + "-changed";
        }
        if (type == List.class) {
            return List.of("changed");
        }
        if (type == Set.class) {
            return Set.of("changed");
        }
        if (type == Map.class) {
            return Map.of("changed", 1);
        }
        if (type == Material.class) {
            return Material.BEDROCK;
        }
        if (type == Biome.class) {
            return Biome.DESERT;
        }
        if (type == Difficulty.class) {
            return current == Difficulty.HARD ? Difficulty.EASY : Difficulty.HARD;
        }
        if (type == GameMode.class) {
            return current == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE;
        }
        throw new IllegalArgumentException("Add a test value for " + type);
    }

    @Test
    void testConcurrentIslandsFallsBackToBentoBox() {
        settings.setConcurrentIslands(0);
        assertEquals(ISLAND_NUMBER, settings.getConcurrentIslands());
        settings.setConcurrentIslands(3);
        assertEquals(3, settings.getConcurrentIslands());
    }

    @Test
    void testIslandTreesCannotBeNegative() {
        settings.setIslandTrees(-5);
        assertEquals(0, settings.getIslandTrees());
    }

    @Test
    void testNullTreeTypesBecomeEmpty() {
        settings.setTreeTypes(null);
        assertEquals(new HashMap<>(), settings.getTreeTypes());
    }

    @Test
    void testPregenLimits() {
        settings.setPregenDelay(0);
        assertEquals(1, settings.getPregenDelay());
        settings.setPregenNumber(-1);
        assertEquals(0, settings.getPregenNumber());
    }
}
