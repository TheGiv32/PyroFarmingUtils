package org.potatodesigns.pyrofarmingutils.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WaterCollectionTest {
    @Test
    void allowsCollectionOnlyFromPermittedSourcesWithAvailableCapacity() {
        assertTrue(WaterCollection.canCollect(0, 4, true, true));
        assertFalse(WaterCollection.canCollect(0, 4, false, true));
        assertFalse(WaterCollection.canCollect(0, 4, true, false));
        assertFalse(WaterCollection.canCollect(4, 4, true, true));
    }

    @Test
    void everySuccessfulCollectionFillsTheCanToCapacity() {
        assertEquals(4, WaterCollection.chargesAfterCollection(0, 4, true));
        assertEquals(4, WaterCollection.chargesAfterCollection(2, 4, true));
        assertEquals(2, WaterCollection.chargesAfterCollection(2, 4, false));
        assertEquals(4, WaterCollection.chargesAfterCollection(4, 4, true));
    }
}