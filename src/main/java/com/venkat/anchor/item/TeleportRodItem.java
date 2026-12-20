package com.venkat.anchor.item;

import com.venkat.anchor.registry.ModBlocks;
import com.venkat.anchor.registry.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * Looks like a fishing rod but never casts a bobber (extends Item, not FishingRodItem).
 * Right-click an Anchor Block to link; right-click air to teleport to the linked anchor.
 */
public class TeleportRodItem extends Item {
	public static final int COOLDOWN_TICKS = 40; // 2 seconds

	public TeleportRodItem(Properties properties) {
		super(properties);
	}

	/** Linking: right-click on an Anchor Block. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (level.getBlockState(pos).getBlock() != ModBlocks.ANCHOR_BLOCK) {
			// Not an anchor: fall through to use() so the rod still teleports.
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		ItemStack stack = context.getItemInHand();
		GlobalPos link = GlobalPos.of(level.dimension(), pos.immutable());
		stack.set(ModComponents.LINKED_ANCHOR, link); // overwrites any previous link

		Player player = context.getPlayer();
		if (player != null) {
			player.sendOverlayMessage(Component.translatable("message.anchor.linked",
					dimensionName(link), pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GREEN));
		}
		level.playSound(null, pos, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Teleport: right-click in air. All logic runs on the server. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel originLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}

		GlobalPos link = stack.get(ModComponents.LINKED_ANCHOR);
		if (link == null) {
			fail(serverPlayer, Component.translatable("message.anchor.not_linked"));
			return InteractionResult.FAIL;
		}

		MinecraftServer server = originLevel.getServer();
		ServerLevel targetLevel = server.getLevel(link.dimension());
		if (targetLevel == null) {
			fail(serverPlayer, Component.translatable("message.anchor.unknown_dimension", link.dimension().identifier().toString()));
			return InteractionResult.FAIL;
		}

		BlockPos anchorPos = link.pos();
		// Force-load the target chunk (synchronous, full status) so we can inspect it.
		targetLevel.getChunk(anchorPos.getX() >> 4, anchorPos.getZ() >> 4);

		if (targetLevel.getBlockState(anchorPos).getBlock() != ModBlocks.ANCHOR_BLOCK) {
			stack.remove(ModComponents.LINKED_ANCHOR);
			fail(serverPlayer, Component.translatable("message.anchor.missing"));
			return InteractionResult.FAIL;
		}

		if (!targetLevel.getBlockState(anchorPos.above()).isAir()
				|| !targetLevel.getBlockState(anchorPos.above(2)).isAir()) {
			fail(serverPlayer, Component.translatable("message.anchor.obstructed"));
			return InteractionResult.FAIL;
		}

		Vec3 origin = serverPlayer.position();
		Vec3 destination = Vec3.atBottomCenterOf(anchorPos.above()); // top-center of the anchor

		effects(originLevel, origin);

		TeleportTransition transition = new TeleportTransition(
				targetLevel,
				destination,
				Vec3.ZERO,
				serverPlayer.getYRot(),
				serverPlayer.getXRot(),
				TeleportTransition.DO_NOTHING);
		if (serverPlayer.teleport(transition) == null) {
			fail(serverPlayer, Component.translatable("message.anchor.failed"));
			return InteractionResult.FAIL;
		}
		serverPlayer.resetFallDistance();

		effects(targetLevel, destination);
		serverPlayer.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
		serverPlayer.sendOverlayMessage(Component.translatable("message.anchor.teleported").withStyle(ChatFormatting.AQUA));
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	@SuppressWarnings("deprecation") // still invoked by ItemStack#addDetailsToTooltip in 26.4.1
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> tooltip, TooltipFlag flag) {
		GlobalPos link = stack.get(ModComponents.LINKED_ANCHOR);
		if (link == null) {
			tooltip.accept(Component.translatable("tooltip.anchor.not_linked").withStyle(ChatFormatting.GRAY));
		} else {
			BlockPos p = link.pos();
			tooltip.accept(Component.translatable("tooltip.anchor.linked_dimension", dimensionName(link)).withStyle(ChatFormatting.GRAY));
			tooltip.accept(Component.translatable("tooltip.anchor.linked_pos", p.getX(), p.getY(), p.getZ()).withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return stack.has(ModComponents.LINKED_ANCHOR) || super.isFoil(stack);
	}

	private static String dimensionName(GlobalPos link) {
		return link.dimension().identifier().toString();
	}

	private static void fail(ServerPlayer player, Component message) {
		player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.RED));
	}

	private static void effects(ServerLevel level, Vec3 pos) {
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
		level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y + 1.0, pos.z, 64, 0.5, 1.0, 0.5, 0.2);
	}
}
