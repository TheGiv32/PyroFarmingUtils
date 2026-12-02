package org.potatodesigns.pyrofarmingutils.listener;

import java.util.Iterator;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.util.BlockIterator;

final class WaterSourceDetector {
    private static final int TARGET_DISTANCE = 5;

    private WaterSourceDetector() {
    }

    static Block findSourceAlongSight(Player player, Block clickedBlock) {
        if (isWaterSource(clickedBlock)) {
            return clickedBlock;
        }
        return findFirstSourceBeforeObstacle(new BlockIterator(player, TARGET_DISTANCE));
    }

    static Block findFirstSourceBeforeObstacle(Iterator<Block> blocks) {
        while (blocks.hasNext()) {
            Block block = blocks.next();
            if (isWaterSource(block)) {
                return block;
            }
            if (block != null && !block.isPassable()) {
                return null;
            }
        }
        return null;
    }

    static boolean isWaterSource(Block block) {
        return block != null
                && block.getType() == Material.WATER
                && block.getBlockData() instanceof Levelled levelled
                && levelled.getLevel() == 0;
    }
}