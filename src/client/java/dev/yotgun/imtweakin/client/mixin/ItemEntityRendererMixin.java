package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.render.ItemPhysics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item Physics: dropped items lie on the ground instead of floating and spinning. Flat items (like ingots) lie
 * down, blocks sit on their base, and each item keeps its own random direction. In the air they tumble (see
 * {@link ItemPhysics}).
 */
@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
	private void imtweakin$tumble(final ItemEntity entity, final ItemEntityRenderState state, final float partialTicks, final CallbackInfo ci) {
		float spin = Modules.ITEM_PHYSICS.enabled() ? ItemPhysics.update(entity, partialTicks, ItemPhysics.flat(state.item.getModelBoundingBox())) : 0.0F;
		((ItemPhysics.SpinState) state).imtweakin$setSpin(spin);
		((ItemPhysics.SpinState) state).imtweakin$setResting(entity.onGround() || entity.isInWater());
	}

	@WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
	private void imtweakin$ground(
		final PoseStack poseStack, final float x, final float y, final float z, final Operation<Void> original, final ItemEntityRenderState state
	) {
		if (!Modules.ITEM_PHYSICS.enabled()) {
			original.call(poseStack, x, y, z);
			return;
		}

		AABB box = state.item.getModelBoundingBox();
		boolean flat = ItemPhysics.flat(box);
		// Only on the ground: in the air the item spins in place around its middle.
		ItemPhysics.SpinState spinState = (ItemPhysics.SpinState) state;
		float lift = spinState.imtweakin$resting() ? ItemPhysics.lift(box, spinState.imtweakin$spin(), flat) : 0.0F;
		if (flat) {
			// Lying down, the model's depth points up, and extra items in the stack are spread along it.
			// Tiny deterministic Y bias from bobOffset prevents Z-fighting between overlapping flat items.
			float depth = (float) box.getZsize();
			float stack = depth * 1.5F * Math.max(0, state.count - 1) / 2.0F;
			float zFightBias = (Math.abs(state.bobOffset) % 1.0F) * 0.004F;
			original.call(poseStack, 0.0F, (float) -box.minZ + stack + 0.005F + zFightBias + lift, 0.0F);
		} else {
			original.call(poseStack, 0.0F, (float) -box.minY + lift, 0.0F);
		}
	}

	@ModifyExpressionValue(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getSpin(FF)F"))
	private float imtweakin$noSpin(final float spin, final ItemEntityRenderState state) {
		return Modules.ITEM_PHYSICS.enabled() ? state.bobOffset : spin;
	}

	@Inject(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V"
		)
	)
	private void imtweakin$layDown(
		final ItemEntityRenderState state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera, final CallbackInfo ci
	) {
		if (!Modules.ITEM_PHYSICS.enabled()) {
			return;
		}

		AABB box = state.item.getModelBoundingBox();
		boolean flat = ItemPhysics.flat(box);
		float spin = ((ItemPhysics.SpinState) state).imtweakin$spin();
		if (flat) {
			// Lying down turns the model's (y, z) into (z, -y): its middle ends up at (centerZ, -centerY). The tumble
			// turns around that point, so the item spins in place instead of swinging around one corner.
			if (spin != 0.0F) {
				float up = (float) (box.minZ + box.maxZ) / 2.0F;
				float along = (float) -(box.minY + box.maxY) / 2.0F;
				poseStack.translate(0.0F, up, along);
				poseStack.rotateDegrees(Axis.XP, spin);
				poseStack.translate(0.0F, -up, -along);
			}

			poseStack.rotate(Axis.XN, (float) (Math.PI / 2.0));
		} else if (spin != 0.0F) {
			// Blocks tumble around their middle.
			float centerY = (float) (box.minY + box.maxY) / 2.0F;
			float centerZ = (float) (box.minZ + box.maxZ) / 2.0F;
			poseStack.translate(0.0F, centerY, centerZ);
			poseStack.rotateDegrees(Axis.XP, spin);
			poseStack.translate(0.0F, -centerY, -centerZ);
		}
	}
}
