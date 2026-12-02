package org.potatodesigns.pyrofarmingutils.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WateringCanCommandTest {
    private static final List<String> PLAYERS = List.of("Alex", "Alice", "Steve");
    private static final List<String> TYPES = List.of("basic", "deluxe");

    @Test
    void suggestsGiveAtRootAndFiltersTheFirstArgument() {
        assertEquals(List.of("give", "reload"), suggestions(new String[0], true));
        assertEquals(List.of("give"), suggestions(new String[]{"G"}, true));
        assertEquals(List.of("reload"), suggestions(new String[]{"r"}, true));
        assertEquals(List.of(), suggestions(new String[]{"water"}, true));
    }

    @Test
    void suggestsConnectedPlayersAsTheSecondArgument() {
        assertEquals(List.of("Alex", "Alice"), suggestions(new String[]{"give", "a"}, true));
        assertEquals(List.of("Steve"), suggestions(new String[]{"give", "st"}, true));
    }

    @Test
    void suggestsConfiguredTypesAsTheThirdArgument() {
        assertEquals(List.of("deluxe"), suggestions(new String[]{"give", "Alex", "d"}, true));
        assertEquals(List.of("basic", "deluxe"), suggestions(new String[]{"give", "Alex", ""}, true));
        assertEquals(List.of(), suggestions(new String[]{"give", "Alex", "missing"}, true));
    }

    @Test
    void suggestionsRespectGivePermissionAtEveryArgumentPosition() {
        assertEquals(List.of(), suggestions(new String[]{""}, false));
        assertEquals(List.of(), suggestions(new String[]{"give", ""}, false));
        assertEquals(List.of(), suggestions(new String[]{"give", "Alex", ""}, false));
        assertEquals(List.of(), suggestions(new String[]{"reload"}, false));
        assertFalse(WateringCanCommand.mayExecuteAdmin(false));
        assertTrue(WateringCanCommand.mayExecuteAdmin(true));
    }

    @Test
    void rejectsInvalidSubcommandsArgumentCountsAndTypes() {
        assertEquals(WateringCanCommand.ArgumentValidation.INVALID_USAGE,
                WateringCanCommand.validateArguments(new String[]{"unknown"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.INVALID_USAGE,
                WateringCanCommand.validateArguments(new String[]{"give", "Alex"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.INVALID_USAGE,
                WateringCanCommand.validateArguments(new String[]{"give", "Alex", "basic", "extra"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.RELOAD,
                WateringCanCommand.validateArguments(new String[]{"reload"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.INVALID_USAGE,
                WateringCanCommand.validateArguments(new String[]{"reload", "extra"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.INVALID_TYPE,
                WateringCanCommand.validateArguments(new String[]{"give", "Alex", "unknown"}, TYPES));
        assertEquals(WateringCanCommand.ArgumentValidation.VALID,
                WateringCanCommand.validateArguments(new String[]{"give", "Alex", "basic"}, TYPES));
    }

    @Test
    void aliasIsRegisteredAlongsideTheCanonicalCommand() {
        assertEquals("pyrofarmingutils", WateringCanCommand.LABEL);
        assertEquals(List.of("pfu"), WateringCanCommand.ALIASES);
    }

    private static List<String> suggestions(String[] arguments, boolean permitted) {
        return WateringCanCommand.suggestions(arguments, permitted, PLAYERS, TYPES);
    }
}