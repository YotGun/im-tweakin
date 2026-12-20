package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.util.Mth;

/** Shared maths for Clear Liquids (15) and Clearer Potion Effects (16). */
public final class EffectVisuals {
	private EffectVisuals() {
	}

	/** "Hide all negative effect visuals" is on: no blindness, darkness or nausea. */
	public static boolean hideNegative() {
		return Modules.POTION_VISUALS.enabled() && Modules.POTION_VISUALS_HIDE_ALL.get();
	}

	/** How strong blindness looks: 1 is vanilla, 0 is none. */
	public static float blindness() {
		if (!Modules.POTION_VISUALS.enabled()) {
			return 1.0F;
		}

		return Modules.POTION_VISUALS_HIDE_ALL.get() ? 0.0F : Modules.POTION_VISUALS_BLINDNESS.getFloat();
	}

	/** Water fog strength: 1 is vanilla, 0 is none. */
	public static float waterFog() {
		return Modules.CLEAR_LIQUIDS.enabled() ? Modules.CLEAR_LIQUIDS_WATER_FOG.getFloat() : 1.0F;
	}

	/** Lava fog strength: 1 is vanilla, 0 is none. */
	public static float lavaFog() {
		return Modules.CLEAR_LIQUIDS.enabled() ? Modules.CLEAR_LIQUIDS_LAVA_FOG.getFloat() : 1.0F;
	}

	/**
	 * Pushes an environment's fog out towards the render distance. At strength 1 the fog is unchanged; at 0 it
	 * starts at the render distance, so only the normal distance fog is left.
	 */
	/** Distance fog strength from Clouds & Fog (48): 1 is vanilla, 0 is none. */
	public static float skyFog() {
		return Modules.SKY.enabled() ? Modules.SKY_FOG.getFloat() : 1.0F;
	}

	public static void thin(final FogData fog, final float strength, final float renderDistance) {
		if (strength >= 1.0F) {
			return;
		}

		if (strength <= 0.0F) {
			float far = Math.max(renderDistance * 1.5F, fog.environmentalEnd);
			fog.environmentalStart = far * 0.75F;
			fog.environmentalEnd = far;
			fog.skyEnd = Math.max(far, fog.skyEnd);
			fog.cloudEnd = Math.max(far, fog.cloudEnd);
			return;
		}

		float clearEnd = Math.max(renderDistance * 1.15F, fog.environmentalEnd);
		float clearStart = clearEnd * 0.65F;
		fog.environmentalStart = Mth.lerp(strength, clearStart, fog.environmentalStart);
		fog.environmentalEnd = Mth.lerp(strength, clearEnd, fog.environmentalEnd);
		fog.skyEnd = Mth.lerp(strength, Math.max(clearEnd, fog.skyEnd), fog.skyEnd);
		fog.cloudEnd = Mth.lerp(strength, Math.max(clearEnd, fog.cloudEnd), fog.cloudEnd);
	}
}
