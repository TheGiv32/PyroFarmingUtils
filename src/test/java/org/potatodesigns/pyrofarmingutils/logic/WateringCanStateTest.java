package org.potatodesigns.pyrofarmingutils.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WateringCanStateTest {
    @Test
    void clampsInvalidPersistentChargeValues() {
        assertEquals(0, WateringCanState.normalize(-3, 4));
        assertEquals(4, WateringCanState.normalize(8, 4));
    }

    @Test
    void oneSuccessfulTransferConsumesOneChargeAndNoOpConsumesNone() {
        assertEquals(2, WateringCanState.afterTransfer(3, 4, 1));
        assertEquals(3, WateringCanState.afterTransfer(3, 4, 0));
    }

    @Test
    void mapsRemainingChargesProportionallyToCustomDurability() {
        assertEquals(0, WateringCanState.durabilityForCharges(0, 4, 100));
        assertEquals(25, WateringCanState.durabilityForCharges(1, 4, 100));
        assertEquals(33, WateringCanState.durabilityForCharges(1, 3, 100));
        assertEquals(100, WateringCanState.durabilityForCharges(4, 4, 100));
    }

    @Test
    void selectsTheFullVisualVariantAndDurabilityAfterACollection() {
        int charges = WaterCollection.chargesAfterCollection(2, 4, true);

        assertEquals("full", WateringCanState.visualVariantForCharges(charges, 4));
        assertEquals(100, WateringCanState.durabilityForCharges(charges, 4, 100));
        assertEquals("empty", WateringCanState.visualVariantForCharges(0, 4));
        assertEquals("full", WateringCanState.visualVariantForCharges(4, 4));
    }

    @Test
    void requiresTheConfiguredCustomDurabilityMaximumOfOneHundred() {
        assertTrue(WateringCanState.hasRequiredCustomDurability(100));
        assertFalse(WateringCanState.hasRequiredCustomDurability(99));
        assertFalse(WateringCanState.hasRequiredCustomDurability(101));
    }
}