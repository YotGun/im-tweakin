package dev.yotgun.imtweakin.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.feature.HealthIndicators;
import dev.yotgun.imtweakin.client.feature.survival.EntityOutlines;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Health indicators (#30): an extra name tag line above the entity's name and score. Added in the same way
 * vanilla adds the score line, so it scales, fades through walls and sneaks exactly like a name tag.
 * Entity outlines (#66) use vanilla's glowing outline.
 */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
	/** Height of one name tag line, as in {@code EntityRenderer.submitNameDisplay}. */
	@Unique
	private static final float IMTWEAKIN$LINE = 9.0F * 1.15F * 0.025F;

	@Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;", at = @At("RETURN"))
	private void imtweakin$extractHealth(final T entity, final float partialTicks, final CallbackInfoReturnable<S> cir) {
		Component label = HealthIndicators.label(entity);
		if (label != null) {
			S state = cir.getReturnValue();
			((FabricRenderState) state).setData(HealthIndicators.LABEL, label);
			if (state.nameTagAttachment == null) {
				state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
			}
		}
	}

	@Inject(
		method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
		at = @At("HEAD")
	)
	private void imtweakin$submitHealth(
		final EntityRenderState state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera, final int offset, final CallbackInfo ci
	) {
		Component label = ((FabricRenderState) state).getData(HealthIndicators.LABEL);
		if (label == null || state.nameTagAttachment == null) {
			return;
		}

		int lines = (state.scoreText != null ? 1 : 0) + (state.nameTag != null ? 1 : 0);
		poseStack.pushPose();
		poseStack.translate(0.0F, lines * IMTWEAKIN$LINE, 0.0F);
		collector.submitNameTag(poseStack, state.nameTagAttachment, offset, label, !state.isDiscrete, state.lightCoords, camera);
		poseStack.popPose();
	}

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
		at = @At("TAIL")
	)
	private void imtweakin$outline(final T entity, final S state, final float partialTicks, final CallbackInfo ci) {
		if (state.outlineColor == 0) {
			state.outlineColor = EntityOutlines.color(entity);
		}
	}
}
