package world.bentobox.poseidon;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.api.addons.Addon;

class PoseidonPladdonTest extends CommonTestSetup {

    @Test
    void testGetAddonAlwaysReturnsTheSameAddon() {
        // A plugin cannot be constructed outside of a plugin class loader
        PoseidonPladdon pladdon = mock(PoseidonPladdon.class, CALLS_REAL_METHODS);
        Addon first = pladdon.getAddon();
        assertInstanceOf(Poseidon.class, first);
        assertSame(first, pladdon.getAddon());
    }
}
