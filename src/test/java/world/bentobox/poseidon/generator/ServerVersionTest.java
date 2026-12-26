package world.bentobox.poseidon.generator;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ServerVersionTest {

    @Test
    public void testOlderVersions() {
        assertFalse(ServerVersion.isAtLeast("1.21.5-R0.1-SNAPSHOT", 26, 4));
        assertFalse(ServerVersion.isAtLeast("26.1.2.build.5-stable", 26, 4));
        assertFalse(ServerVersion.isAtLeast("26.3.build.278-stable", 26, 4));
    }

    @Test
    public void testSameOrLaterVersions() {
        assertTrue(ServerVersion.isAtLeast("26.4.build.71-alpha", 26, 4));
        assertTrue(ServerVersion.isAtLeast("26.4.1.build.90-beta", 26, 4));
        assertTrue(ServerVersion.isAtLeast("26.10.build.1-alpha", 26, 4));
        assertTrue(ServerVersion.isAtLeast("27.1.build.1-alpha", 26, 4));
    }

    @Test
    public void testUnreadableVersion() {
        assertFalse(ServerVersion.isAtLeast("", 26, 4));
        assertFalse(ServerVersion.isAtLeast("unknown", 26, 4));
    }
}
