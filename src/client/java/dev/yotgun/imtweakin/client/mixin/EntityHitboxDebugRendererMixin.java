package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.render.BetterHitboxes;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Better Hitboxes: the vanilla F3 + B hitboxes. Returns a no-op {@link GizmoProperties} stub instead of null
 * when an element is hidden so chained calls never throw NPE.
 */
@Mixin(EntityHitboxDebugRenderer.class)
abstract class EntityHitboxDebugRendererMixin {
	private static final String CUBOID = "Lnet/minecraft/gizmos/Gizmos;cuboid(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/gizmos/GizmoStyle;)Lnet/minecraft/gizmos/GizmoProperties;";

	@Unique
	private static final GizmoProperties IM_NO_OP = new GizmoProperties() {
		@Override
		public GizmoProperties withEntityHitboxes() {
			return this;
		}

		@Override
		public GizmoProperties setAlwaysOnTop() {
			return this;
		}

		@Override
		public GizmoProperties persistForMillis(final int milliseconds) {
			return this;
		}

		@Override
		public GizmoProperties fadeOut() {
			return this;
		}
	};

	@WrapOperation(method = "showHitboxes", at = @At(value = "INVOKE", target = CUBOID, ordinal = 0))
	private GizmoProperties imtweakin$box(final AABB box, final GizmoStyle style, final Operation<GizmoProperties> original) {
		return original.call(box, BetterHitboxes.active() ? BetterHitboxes.box(style) : style);
	}

	@WrapOperation(method = "showHitboxes", at = @At(value = "INVOKE", target = CUBOID, ordinal = 2))
	private GizmoProperties imtweakin$eyeLine(final AABB box, final GizmoStyle style, final Operation<GizmoProperties> original) {
		if (!BetterHitboxes.active()) {
			return original.call(box, style);
		}

		return BetterHitboxes.showEyeLine() ? original.call(box, BetterHitboxes.eyeLine(style)) : IM_NO_OP;
	}

	@WrapOperation(
		method = "showHitboxes",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/gizmos/Gizmos;arrow(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)Lnet/minecraft/gizmos/GizmoProperties;",
			ordinal = 0
		)
	)
	private GizmoProperties imtweakin$lookArrow(final Vec3 start, final Vec3 end, final int color, final Operation<GizmoProperties> original) {
		if (!BetterHitboxes.active()) {
			return original.call(start, end, color);
		}

		return BetterHitboxes.showLookArrow() ? Gizmos.arrow(start, end, BetterHitboxes.lookColor(), BetterHitboxes.lookWidth()) : IM_NO_OP;
	}
}
