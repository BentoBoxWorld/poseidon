package world.bentobox.poseidon.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.commands.CompositeCommand;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.poseidon.CommonTestSetup;

class IslandAboutCommandTest extends CommonTestSetup {

    private IslandAboutCommand command;

    @Override
    @BeforeEach
    public void setUp() throws Exception {
        super.setUp();
        when(addon.getDescription()).thenReturn(new AddonDescription.Builder("main", "Poseidon", "9.8.7").build());
        CompositeCommand parent = mock(CompositeCommand.class);
        when(parent.getAddon()).thenReturn(addon);
        command = new IslandAboutCommand(parent);
    }

    @Test
    void testSetup() {
        assertEquals("about", command.getLabel());
        assertEquals(List.of("ab"), command.getAliases());
        assertEquals("commands.island.about.description", command.getDescription());
    }

    @Test
    void testExecuteShowsVersion() {
        User user = mock(User.class);
        assertTrue(command.execute(user, "about", List.of()));
        verify(user).sendRawMessage("About Poseidon 9.8.7:");
    }
}
