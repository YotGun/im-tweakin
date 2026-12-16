package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Low Fire (1) with "Also In-World Fire": flames on burning entities (other players, mobs, yourself in third person). */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@WrapOperation(
		method = "submit",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V")
	)
	private void imtweakin$lowWorldFire(
		final SubmitNodeCollector collector, final PoseStack poseStack, final EntityRenderState state, final Quaternionf rotation, final Operation<Void> original
	) {
		if (!(Modules.LOW_FIRE.enabled() && Modules.LOW_FIRE_WORLD.get())) {
			original.call(collector, poseStack, state, rotation);
			return;
		}

		if (Modules.LOW_FIRE_HIDE.get()) {
			return;
		}

		// Squash the flames towards the entity's feet; lowering them would push them into the ground.
		poseStack.pushPose();
		poseStack.scale(1.0F, 1.0F - 0.75F * Modules.LOW_FIRE_LOWER_BY.getFloat(), 1.0F);
		original.call(collector, poseStack, state, rotation);
		poseStack.popPose();
	}
}
