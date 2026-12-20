package com.venkat.anchor.block;

import net.minecraft.world.level.block.Block;

/**
 * A plain block (no block entity). Drops itself via data/anchor/loot_table/blocks/anchor_block.json.
 * Note: as of 26.x, blocks no longer declare a MapCodec via codec().
 */
public class AnchorBlock extends Block {
	public AnchorBlock(Properties properties) {
		super(properties);
	}
}
