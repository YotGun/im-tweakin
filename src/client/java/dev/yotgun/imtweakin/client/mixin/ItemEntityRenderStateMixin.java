package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.ItemPhysics;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Item Physics: carries the item's tumble angle from the entity to the renderer. */
@Mixin(ItemEntityRenderState.class)
abstract class ItemEntityRenderStateMixin implements ItemPhysics.SpinState {
	@Unique
	private float imtweakin$spin;

	@Unique
	private boolean imtweakin$resting;

	@Override
	public float imtweakin$spin() {
		return this.imtweakin$spin;
	}

	@Override
	public void imtweakin$setSpin(final float spin) {
		this.imtweakin$spin = spin;
	}

	@Override
	public boolean imtweakin$resting() {
		return this.imtweakin$resting;
	}

	@Override
	public void imtweakin$setResting(final boolean resting) {
		this.imtweakin$resting = resting;
	}
}
