package com.venkat.anchor.registry;

import com.venkat.anchor.AnchorMod;
import com.venkat.anchor.block.AnchorBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	public static final ResourceKey<Block> ANCHOR_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, AnchorMod.id("anchor_block"));

	public static final Block ANCHOR_BLOCK = Registry.register(
			BuiltInRegistries.BLOCK,
			ANCHOR_BLOCK_KEY,
			new AnchorBlock(BlockBehaviour.Properties.of()
					.setId(ANCHOR_BLOCK_KEY)
					.mapColor(MapColor.COLOR_PURPLE)
					.strength(5.0F, 1200.0F)
					.requiresCorrectToolForDrops()
					.sound(BlockSoundSets.LODESTONE)
					.lightLevel(state -> 7))
	);

	private ModBlocks() {
	}

	public static void init() {
		// Class loading triggers registration.
	}
}
