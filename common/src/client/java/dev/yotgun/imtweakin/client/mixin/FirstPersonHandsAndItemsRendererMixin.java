package dev.yotgun.imtweakin.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Held Items (6), Low Shield (4) and Short Sword. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
	/** Moves the whole hand (in view space) right after vanilla starts drawing it. */
	@Inject(
		method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER)
	)
	private void imtweakin$moveHand(
		final PlayerRenderState playerState,
		final FirstPersonHandsAndItemsRenderState state,
		final float partialTicks,
		final float xRot,
		final InteractionHand hand,
		final float attack,
		final ItemStack itemStack,
		final float inverseArmHeight,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final int lightCoords,
		final CallbackInfo ci
	) {
		if (Modules.LOW_SHIELD.enabled() && itemStack.has(DataComponents.BLOCKS_ATTACKS)) {
			poseStack.translate(0.0F, -0.5F * Modules.LOW_SHIELD_LOWER_BY.getFloat(), 0.0F);
		}

		if (Modules.HELD_ITEMS.enabled()) {
			boolean main = hand == InteractionHand.MAIN_HAND;
			// Positive X moves each hand outwards, so the same numbers look the same for both hands.
			float outwards = imtweakin$side(playerState, hand);
			poseStack.translate(
				outwards * (main ? Modules.HELD_MAIN_X : Modules.HELD_OFF_X).getFloat(),
				(main ? Modules.HELD_MAIN_Y : Modules.HELD_OFF_Y).getFloat(),
				(main ? Modules.HELD_MAIN_Z : Modules.HELD_OFF_Z).getFloat()
			);
		}
	}

	/**
	 * Rotates and resizes only the item (not the arm), around the item itself. Short Sword squashes swords to a
	 * fraction of their height, like the short-sword PvP resource packs.
	 */
	@Inject(
		method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V")
	)
	private void imtweakin$transformItem(
		final PlayerRenderState playerState,
		final FirstPersonHandsAndItemsRenderState state,
		final float partialTicks,
		final float xRot,
		final InteractionHand hand,
		final float attack,
		final ItemStack itemStack,
		final float inverseArmHeight,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final int lightCoords,
		final CallbackInfo ci
	) {
		if (Modules.HELD_ITEMS.enabled()) {
			imtweakin$heldItem(playerState, hand, poseStack);
		}

		if (Modules.SHORT_SWORD.enabled() && itemStack.is(ItemTags.SWORDS)) {
			poseStack.scale(1.0F, Modules.SHORT_SWORD_HEIGHT.getFloat(), 1.0F);
		}
	}

	@Unique
	private static void imtweakin$heldItem(final PlayerRenderState playerState, final InteractionHand hand, final PoseStack poseStack) {
		boolean main = hand == InteractionHand.MAIN_HAND;
		float outwards = imtweakin$side(playerState, hand);
		float pitch = (main ? Modules.HELD_MAIN_PITCH : Modules.HELD_OFF_PITCH).getFloat();
		float yaw = (main ? Modules.HELD_MAIN_YAW : Modules.HELD_OFF_YAW).getFloat();
		float roll = (main ? Modules.HELD_MAIN_ROLL : Modules.HELD_OFF_ROLL).getFloat();
		float scale = (main ? Modules.HELD_MAIN_SCALE : Modules.HELD_OFF_SCALE).getFloat();
		if (pitch != 0.0F) {
			poseStack.rotateDegrees(Axis.XP, pitch);
		}

		if (yaw != 0.0F) {
			poseStack.rotateDegrees(Axis.YP, outwards * yaw);
		}

		if (roll != 0.0F) {
			poseStack.rotateDegrees(Axis.ZP, outwards * roll);
		}

		if (scale != 1.0F) {
			poseStack.scale(scale, scale, scale);
		}
	}

	/** 1 for a hand on the right of the screen, -1 for the left (left-handed players swap them). */
	@Unique
	private static float imtweakin$side(final PlayerRenderState playerState, final InteractionHand hand) {
		HumanoidArm mainArm = playerState.avatarRenderState != null ? playerState.avatarRenderState.mainArm : HumanoidArm.RIGHT;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite();
		return arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
	}
}
