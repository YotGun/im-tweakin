package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.ItemPhysics;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Item Physics: remembers how far a dropped item has tumbled, so the tumble carries on smoothly. */
@Mixin(ItemEntity.class)
abstract class ItemEntityTumbleMixin implements ItemPhysics.Tumbling {
	@Unique
	private float imtweakin$spin;

	@Unique
	private float imtweakin$lastAge = -1.0F;

	@Override
	public float imtweakin$spin() {
		return this.imtweakin$spin;
	}

	@Override
	public void imtweakin$setSpin(final float spin) {
		this.imtweakin$spin = spin;
	}

	@Override
	public float imtweakin$lastAge() {
		return this.imtweakin$lastAge;
	}

	@Override
	public void imtweakin$setLastAge(final float age) {
		this.imtweakin$lastAge = age;
	}
}
