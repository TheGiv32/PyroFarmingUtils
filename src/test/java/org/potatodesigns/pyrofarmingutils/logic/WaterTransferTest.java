package org.potatodesigns.pyrofarmingutils.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WaterTransferTest {
    @Test
    void transfersOnlyTheRemainingCapacity() {
        assertEquals(new WaterTransfer.Result(20, 3), WaterTransfer.calculate(17, 20, 5));
    }

    @Test
    void reportsNoTransferWhenStationIsFull() {
        assertEquals(new WaterTransfer.Result(20, 0), WaterTransfer.calculate(20, 20, 5));
    }

    @Test
    void wateringStationTransfersConfiguredDoseAndConsumesOneChargeOnlyWhenWaterMoves() {
        WaterTransfer.Result transfer = WaterTransfer.calculate(40, 100, 25);

        assertEquals(new WaterTransfer.Result(65, 25), transfer);
        assertEquals(2, WateringCanState.afterTransfer(3, 4, transfer.transferred()));

        WaterTransfer.Result fullStation = WaterTransfer.calculate(100, 100, 25);
        assertEquals(0, fullStation.transferred());
        assertEquals(3, WateringCanState.afterTransfer(3, 4, fullStation.transferred()));
    }

    @Test
    void doesNotOverflowWhenDoseIsLarge() {
        assertEquals(new WaterTransfer.Result(20, 19), WaterTransfer.calculate(1, 20, Integer.MAX_VALUE));
    }
}