package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.config.SliderSetting;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Particle Control (14): spawns only a fraction of some particle types. */
public final class ParticleFilter {
	private static final Map<ParticleType<?>, SliderSetting> AMOUNTS = new IdentityHashMap<>();

	static {
		AMOUNTS.put(ParticleTypes.CRIT, Modules.PARTICLES_CRIT);
		AMOUNTS.put(ParticleTypes.ENCHANTED_HIT, Modules.PARTICLES_ENCHANTED_HIT);
		AMOUNTS.put(ParticleTypes.TOTEM_OF_UNDYING, Modules.PARTICLES_TOTEM);
		AMOUNTS.put(ParticleTypes.EXPLOSION, Modules.PARTICLES_EXPLOSION);
		AMOUNTS.put(ParticleTypes.EXPLOSION_EMITTER, Modules.PARTICLES_EXPLOSION);
		AMOUNTS.put(ParticleTypes.EFFECT, Modules.PARTICLES_POTION);
		AMOUNTS.put(ParticleTypes.ENTITY_EFFECT, Modules.PARTICLES_POTION);
		AMOUNTS.put(ParticleTypes.INSTANT_EFFECT, Modules.PARTICLES_POTION);
	}

	private ParticleFilter() {
	}

	public static boolean keep(final ParticleType<?> type, final RandomSource random) {
		if (!Modules.PARTICLES.enabled()) {
			return true;
		}

		return keep(AMOUNTS.get(type), random);
	}

	/** Block-breaking particles are created directly rather than by type. */
	public static boolean keepBlockBreak(final RandomSource random) {
		return !Modules.PARTICLES.enabled() || keep(Modules.PARTICLES_BLOCK_BREAK, random);
	}

	private static boolean keep(final @Nullable SliderSetting amount, final RandomSource random) {
		if (amount == null) {
			return true;
		}

		double fraction = amount.get();
		return fraction >= 1.0 || fraction > 0.0 && random.nextDouble() < fraction;
	}
}
