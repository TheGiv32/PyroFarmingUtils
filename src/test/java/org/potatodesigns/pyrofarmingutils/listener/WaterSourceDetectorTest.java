package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Iterator;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.junit.jupiter.api.Test;

class WaterSourceDetectorTest {
    @Test
    void findsShallowWaterSourceBeforeTheFirstSolidBlock() {
        Block source = block(Material.WATER, 0);

        Block result = WaterSourceDetector.findFirstSourceBeforeObstacle(List.of(
                block(Material.AIR, 0), source, block(Material.SAND, 0)).iterator());

        assertTrue(WaterSourceDetector.isWaterSource(result));
        assertSame(source, result);
    }

    @Test
    void doesNotSeeWaterBehindSandOrGravel() {
        for (Material obstacle : List.of(Material.SAND, Material.GRAVEL)) {
            Block result = WaterSourceDetector.findFirstSourceBeforeObstacle(List.of(
                    block(Material.AIR, 0), block(obstacle, 0), block(Material.WATER, 0)).iterator());

            assertNull(result);
        }
    }

    @Test
    void findsSourceWaterAfterFlowingWaterButNeverAcceptsFlowingWaterItself() {
        Block source = block(Material.WATER, 0);
        Block result = WaterSourceDetector.findFirstSourceBeforeObstacle(List.of(
                block(Material.WATER, 1), source).iterator());

        assertSame(source, result);
        assertFalse(WaterSourceDetector.isWaterSource(block(Material.WATER, 1)));
    }

    @Test
    void onlyAcceptsWaterSourceBlocksAndNotFlowingWater() {
        assertTrue(WaterSourceDetector.isWaterSource(block(Material.WATER, 0)));
        assertFalse(WaterSourceDetector.isWaterSource(block(Material.WATER, 1)));
        assertFalse(WaterSourceDetector.isWaterSource(block(Material.STONE, 0)));
        assertFalse(WaterSourceDetector.isWaterSource(null));
    }

    private static Block block(Material material, int level) {
        Levelled blockData = (Levelled) Proxy.newProxyInstance(Levelled.class.getClassLoader(),
                new Class<?>[]{Levelled.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getLevel")) {
                        return level;
                    }
                    return null;
                });
        return (Block) Proxy.newProxyInstance(Block.class.getClassLoader(), new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> material;
                    case "getBlockData" -> blockData;
                    case "isPassable" -> material != Material.SAND
                            && material != Material.GRAVEL && material != Material.STONE;
                    default -> null;
                });
    }
}