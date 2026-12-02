package org.potatodesigns.pyrofarmingutils.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BushFruitInventoryDiffTest {
    private final BushFruitIdentity blackberry = new BushFruitIdentity("blackberry", "blackberry_bush", 1.25);

    @Test
    void recognizesOneFruitAddedToAnExistingStack() {
        assertEquals(blackberry, BushFruitInventoryDiff.findSingleAddedFruit(
                Map.of(blackberry, 4), Map.of(blackberry, 5)).orElseThrow());
    }

    @Test
    void ignoresUnchangedOrRemovedFruit() {
        assertTrue(BushFruitInventoryDiff.findSingleAddedFruit(
                Map.of(blackberry, 4), Map.of(blackberry, 4)).isEmpty());
        assertTrue(BushFruitInventoryDiff.findSingleAddedFruit(
                Map.of(blackberry, 4), Map.of(blackberry, 3)).isEmpty());
    }

    @Test
    void refusesAmbiguousInventoryDeltas() {
        BushFruitIdentity blueberry = new BushFruitIdentity("blueberry", "blueberry_bush", 2.0);

        assertTrue(BushFruitInventoryDiff.findSingleAddedFruit(
                Map.of(), Map.of(blackberry, 2)).isEmpty());
        assertTrue(BushFruitInventoryDiff.findSingleAddedFruit(
                Map.of(), Map.of(blackberry, 1, blueberry, 1)).isEmpty());
    }

    @Test
    void onlyRecognizesItemsWithAllPyroFarmingBushFruitMarkers() {
        assertEquals(blackberry, BushFruitIdentity.fromPyroMarkers("blackberry", "blackberry_bush", 1.25)
                .orElseThrow());
        assertTrue(BushFruitIdentity.fromPyroMarkers(null, "blackberry_bush", 1.25).isEmpty());
        assertTrue(BushFruitIdentity.fromPyroMarkers("blackberry", null, 1.25).isEmpty());
        assertTrue(BushFruitIdentity.fromPyroMarkers("blackberry", "blackberry_bush", null).isEmpty());
    }
}