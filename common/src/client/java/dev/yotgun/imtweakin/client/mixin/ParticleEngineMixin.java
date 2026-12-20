package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

	/** True while createParticle adds its particle, guarded by try/finally so exceptions never leave it stuck true. */
	@Unique
	private boolean imtweakin$creatingByType;

	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void imtweakin$filterByType(
		final ParticleOptions options, final double x, final double y, final double z, final double xa, final double ya, final double za,
		final CallbackInfoReturnable<Particle> cir
	) {
		if (!ParticleFilter.keep(options.getType(), this.random)) {
			cir.setReturnValue(null);
		}
	}

	@WrapOperation(method = "createParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
	private void imtweakin$markCreatingByType(final ParticleEngine engine, final Particle particle, final Operation<Void> original) {
		this.imtweakin$creatingByType = true;
		try {
			original.call(engine, particle);
		} finally {
			this.imtweakin$creatingByType = false;
		}
	}

	/** Block-breaking and mining particles are added directly by ClientLevel, not through createParticle. */
	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void imtweakin$filterBlockBreak(final Particle particle, final CallbackInfo ci) {
		if (!this.imtweakin$creatingByType && particle instanceof TerrainParticle && !ParticleFilter.keepBlockBreak(this.random)) {
			ci.cancel();
		}
	}
}
