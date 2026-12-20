package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.gizmos.ArrowGizmo;
import net.minecraft.gizmos.GizmoStyle;

/**
 * Better Hitboxes: restyles the vanilla entity hitboxes (F3 + B). The box gets a colour (or RGB) and a
 * thickness; the red eye-height line and the blue look-direction arrow can each be recoloured or hidden.
 */
public final class BetterHitboxes {
	private BetterHitboxes() {
	}

	public static boolean active() {
		return Modules.BETTER_HITBOXES.enabled();
	}

	private static float width(final float vanilla) {
		return vanilla * (float) Modules.BETTER_HITBOXES_THICKNESS.get();
	}

	public static GizmoStyle box(final GizmoStyle vanilla) {
		int color = Modules.BETTER_HITBOXES_RGB.get()
			? Rainbow.color(Modules.BETTER_HITBOXES_COLOR.get(), Modules.BETTER_HITBOXES_RGB_SPEED.get())
			: Modules.BETTER_HITBOXES_COLOR.get();
		return new GizmoStyle(color, width(vanilla.strokeWidth()), vanilla.fill());
	}

	public static boolean showEyeLine() {
		return Modules.BETTER_HITBOXES_EYE_LINE.get();
	}

	public static GizmoStyle eyeLine(final GizmoStyle vanilla) {
		return new GizmoStyle(Modules.BETTER_HITBOXES_EYE_LINE_COLOR.get(), width(vanilla.strokeWidth()), vanilla.fill());
	}

	public static boolean showLookArrow() {
		return Modules.BETTER_HITBOXES_LOOK.get();
	}

	public static int lookColor() {
		return Modules.BETTER_HITBOXES_LOOK_COLOR.get();
	}

	public static float lookWidth() {
		return width(ArrowGizmo.DEFAULT_WIDTH);
	}
}
