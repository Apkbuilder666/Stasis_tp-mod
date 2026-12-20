package com.venkat.anchor.test;

import com.venkat.anchor.item.TeleportRodItem;
import com.venkat.anchor.registry.ModBlocks;
import com.venkat.anchor.registry.ModComponents;
import com.venkat.anchor.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side automated tests covering the manual test plan: link, same-dimension teleport,
 * Overworld -> Nether -> Overworld, broken anchor, obstruction, unlinked rod, persistence (codec
 * round-trips used for player saves / relogs and for network sync), loot and recipes.
 */
public class AnchorGameTests {
	private static final BlockPos ANCHOR = new BlockPos(2, 1, 2);

	@SuppressWarnings("removal") // still the only helper that yields a real, level-joined ServerPlayer
	private static ServerPlayer playerWithRod(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TELEPORT_ROD));
		return player;
	}

	private static InteractionResult link(ServerPlayer player, BlockPos absPos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absPos), Direction.UP, absPos, false);
		return ModItems.TELEPORT_ROD.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	private static InteractionResult teleport(ServerPlayer player) {
		return ModItems.TELEPORT_ROD.use(player.level(), player, InteractionHand.MAIN_HAND);
	}

	@GameTest
	public void linkAndTeleportSameDimension(GameTestHelper helper) {
		helper.setBlock(ANCHOR, ModBlocks.ANCHOR_BLOCK);
		BlockPos abs = helper.absolutePos(ANCHOR);
		ServerPlayer player = playerWithRod(helper);
		ItemStack rod = player.getMainHandItem();

		helper.assertTrue(link(player, abs).consumesAction(), "useOn on anchor should succeed");
		helper.assertValueEqual(rod.get(ModComponents.LINKED_ANCHOR), GlobalPos.of(helper.getLevel().dimension(), abs), "linked pos");

		// Re-linking to another anchor overwrites the old link.
		BlockPos other = ANCHOR.east(2);
		helper.setBlock(other, ModBlocks.ANCHOR_BLOCK);
		link(player, helper.absolutePos(other));
		helper.assertValueEqual(rod.get(ModComponents.LINKED_ANCHOR).pos(), helper.absolutePos(other), "relinked pos");
		link(player, abs);

		player.setYRot(123.0F);
		player.setXRot(-20.0F);
		player.teleportTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 6.5); // somewhere else
		helper.assertTrue(teleport(player).consumesAction(), "teleport should succeed");
		helper.assertValueEqual(player.position(), Vec3.atBottomCenterOf(abs.above()), "player position");
		helper.assertValueEqual(player.getYRot(), 123.0F, "yaw kept");
		helper.assertValueEqual(player.getXRot(), -20.0F, "pitch kept");
		helper.assertTrue(player.getCooldowns().isOnCooldown(rod), "cooldown applied");
		helper.assertTrue(player.getMainHandItem().is(ModItems.TELEPORT_ROD), "rod not consumed");

		// While on cooldown the server will not call use() (vanilla gate), so just check it's a 2s cooldown.
		helper.assertValueEqual(TeleportRodItem.COOLDOWN_TICKS, 40, "cooldown ticks");
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void teleportOverworldToNetherAndBack(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
		helper.assertTrue(nether != null, "nether exists");

		BlockPos netherAnchor = new BlockPos(8, 70, 8);
		nether.getChunk(netherAnchor.getX() >> 4, netherAnchor.getZ() >> 4);
		nether.setBlockAndUpdate(netherAnchor, ModBlocks.ANCHOR_BLOCK.defaultBlockState());
		nether.setBlockAndUpdate(netherAnchor.above(), Blocks.AIR.defaultBlockState());
		nether.setBlockAndUpdate(netherAnchor.above(2), Blocks.AIR.defaultBlockState());

		helper.setBlock(ANCHOR, ModBlocks.ANCHOR_BLOCK);
		BlockPos owAnchor = helper.absolutePos(ANCHOR);

		ServerPlayer player = playerWithRod(helper);
		ItemStack rod = player.getMainHandItem();
		rod.set(ModComponents.LINKED_ANCHOR, GlobalPos.of(Level.NETHER, netherAnchor));

		helper.assertTrue(teleport(player).consumesAction(), "teleport to nether");
		helper.assertValueEqual(player.level().dimension(), Level.NETHER, "now in nether");
		helper.assertValueEqual(player.position(), Vec3.atBottomCenterOf(netherAnchor.above()), "nether position");

		// Link to the overworld anchor and go back.
		ItemStack rodNow = player.getMainHandItem();
		helper.assertTrue(rodNow.is(ModItems.TELEPORT_ROD), "rod still held after dimension change");
		rodNow.set(ModComponents.LINKED_ANCHOR, GlobalPos.of(overworld.dimension(), owAnchor));
		player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(rodNow));
		helper.assertTrue(teleport(player).consumesAction(), "teleport back to overworld");
		helper.assertValueEqual(player.level().dimension(), overworld.dimension(), "back in overworld");
		helper.assertValueEqual(player.position(), Vec3.atBottomCenterOf(owAnchor.above()), "overworld position");

		nether.setBlockAndUpdate(netherAnchor, Blocks.AIR.defaultBlockState());
		helper.succeed();
	}

	@GameTest
	public void brokenAnchorClearsLink(GameTestHelper helper) {
		helper.setBlock(ANCHOR, ModBlocks.ANCHOR_BLOCK);
		BlockPos abs = helper.absolutePos(ANCHOR);
		ServerPlayer player = playerWithRod(helper);
		link(player, abs);

		// Break the anchor: it must drop itself.
		helper.getLevel().destroyBlock(abs, true);
		helper.assertItemEntityPresent(ModItems.ANCHOR_BLOCK, ANCHOR, 2.0);
		helper.killAllEntitiesOfClass(ItemEntity.class);

		Vec3 before = player.position();
		helper.assertValueEqual(teleport(player), InteractionResult.FAIL, "teleport fails");
		helper.assertValueEqual(player.position(), before, "player did not move");
		helper.assertTrue(!player.getMainHandItem().has(ModComponents.LINKED_ANCHOR), "link cleared");
		helper.succeed();
	}

	@GameTest
	public void obstructedAnchorDoesNotTeleport(GameTestHelper helper) {
		helper.setBlock(ANCHOR, ModBlocks.ANCHOR_BLOCK);
		helper.setBlock(ANCHOR.above(2), Blocks.STONE);
		BlockPos abs = helper.absolutePos(ANCHOR);
		ServerPlayer player = playerWithRod(helper);
		link(player, abs);

		Vec3 before = player.position();
		helper.assertValueEqual(teleport(player), InteractionResult.FAIL, "teleport fails");
		helper.assertValueEqual(player.position(), before, "player did not move");
		helper.assertTrue(player.getMainHandItem().has(ModComponents.LINKED_ANCHOR), "link kept");
		helper.assertTrue(!player.getCooldowns().isOnCooldown(player.getMainHandItem()), "no cooldown on failure");
		helper.succeed();
	}

	@GameTest
	public void unlinkedRodFails(GameTestHelper helper) {
		ServerPlayer player = playerWithRod(helper);
		Vec3 before = player.position();
		helper.assertValueEqual(teleport(player), InteractionResult.FAIL, "unlinked fails");
		helper.assertValueEqual(player.position(), before, "player did not move");

		// useOn a non-anchor block passes through (does not link).
		helper.setBlock(ANCHOR, Blocks.STONE);
		helper.assertValueEqual(link(player, helper.absolutePos(ANCHOR)), InteractionResult.PASS, "non-anchor passes");
		helper.assertTrue(!player.getMainHandItem().has(ModComponents.LINKED_ANCHOR), "still unlinked");
		helper.succeed();
	}

	@GameTest
	public void linkComponentPersistsAndSyncs(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		ItemStack rod = new ItemStack(ModItems.TELEPORT_ROD);
		GlobalPos link = GlobalPos.of(Level.NETHER, new BlockPos(-123, 45, 6789));
		rod.set(ModComponents.LINKED_ANCHOR, link);

		// Disk: the same codec path used for player inventories (relog) and ItemEntity saves (dropped items).
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, rod).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertValueEqual(loaded.get(ModComponents.LINKED_ANCHOR), link, "codec round-trip");
		helper.assertTrue(saved.toString().contains("anchor:linked_anchor"), "component id in saved data: " + saved);

		// Network.
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
		ItemStack.STREAM_CODEC.encode(buf, rod);
		ItemStack synced = ItemStack.STREAM_CODEC.decode(buf);
		helper.assertValueEqual(synced.get(ModComponents.LINKED_ANCHOR), link, "stream codec round-trip");

		// Dropped item keeps the component.
		ItemEntity dropped = new ItemEntity(helper.getLevel(), 0, 0, 0, rod.copy());
		helper.assertValueEqual(dropped.getItem().get(ModComponents.LINKED_ANCHOR), link, "dropped item keeps link");
		helper.succeed();
	}

	@GameTest
	public void recipesLoaded(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (String id : new String[] {"anchor_block", "teleport_rod"}) {
			var key = ResourceKey.create(Registries.RECIPE, com.venkat.anchor.AnchorMod.id(id));
			helper.assertTrue(recipes.byKey(key).isPresent(), "recipe anchor:" + id + " loaded");
		}
		helper.succeed();
	}
}
