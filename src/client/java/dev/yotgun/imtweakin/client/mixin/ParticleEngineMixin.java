package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.ParticleFilter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Particle Control (14). Dropping a particle before it is created costs nothing, so this also helps performance. */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@Shadow
	@Final
	private RandomSource random;

	/** True while createParticle runs, so particles it adds (e.g. running dust) are not counted as block breaking. */
	@Unique
	private boolean imtweakin$creatingByType;

	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void imtweakin$filterByType(
		final ParticleOptions options, final double x, final double y, final double z, final double xa, final double ya, final double za,
		final CallbackInfoReturnable<Particle> cir
	) {
		if (!ParticleFilter.keep(options.getType(), this.random)) {
			cir.setReturnValue(null);
		} else {
			this.imtweakin$creatingByType = true;
		}
	}

	@Inject(method = "createParticle", at = @At("RETURN"))
	private void imtweakin$doneCreating(final CallbackInfoReturnable<Particle> cir) {
		this.imtweakin$creatingByType = false;
	}

	/** Block-breaking and mining particles are added directly by ClientLevel, not through createParticle. */
	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void imtweakin$filterBlockBreak(final Particle particle, final CallbackInfo ci) {
		if (!this.imtweakin$creatingByType && particle instanceof TerrainParticle && !ParticleFilter.keepBlockBreak(this.random)) {
			ci.cancel();
		}
	}
}
