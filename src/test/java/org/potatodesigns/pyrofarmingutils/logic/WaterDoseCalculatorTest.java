package org.potatodesigns.pyrofarmingutils.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WaterDoseCalculatorTest {
    @Test
    void truncatesBaseAndUpgradeBonusLikePyroFarming() {
        assertEquals(7, WaterDoseCalculator.calculate(5, 2.9, false, false));
    }

    @Test
    void appliesBoostWithFloorForNonOperators() {
        assertEquals(10, WaterDoseCalculator.calculate(7, 0, true, false));
    }

    @Test
    void doesNotApplyBoostToOperators() {
        assertEquals(7, WaterDoseCalculator.calculate(7, 0, true, true));
    }
}