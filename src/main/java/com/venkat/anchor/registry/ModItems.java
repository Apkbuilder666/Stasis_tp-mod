package com.venkat.anchor.registry;

import com.venkat.anchor.AnchorMod;
import com.venkat.anchor.item.TeleportRodItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ModItems {
	public static final ResourceKey<Item> ANCHOR_BLOCK_KEY = ResourceKey.create(Registries.ITEM, AnchorMod.id("anchor_block"));
	public static final ResourceKey<Item> TELEPORT_ROD_KEY = ResourceKey.create(Registries.ITEM, AnchorMod.id("teleport_rod"));

	public static final Item ANCHOR_BLOCK = Registry.register(
			BuiltInRegistries.ITEM,
			ANCHOR_BLOCK_KEY,
			new BlockItem(ModBlocks.ANCHOR_BLOCK, new Item.Properties().setId(ANCHOR_BLOCK_KEY).useBlockDescriptionPrefix())
	);

	public static final Item TELEPORT_ROD = Registry.register(
			BuiltInRegistries.ITEM,
			TELEPORT_ROD_KEY,
			new TeleportRodItem(new Item.Properties().setId(TELEPORT_ROD_KEY).stacksTo(1))
	);

	public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, AnchorMod.id("anchor"));

	public static final CreativeModeTab TAB = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			TAB_KEY,
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.anchor"))
					.icon(() -> new ItemStack(TELEPORT_ROD))
					.displayItems((params, output) -> {
						output.accept(ANCHOR_BLOCK);
						output.accept(TELEPORT_ROD);
					})
					.build()
	);

	private ModItems() {
	}

	public static void init() {
		// Class loading triggers registration.
	}
}
