package dev.yotgun.imtweakin.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yotgun.imtweakin.server.GameplayGrants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerSaveMixin {
	// Vanilla (Fabric) reads abilities.mayfly; NeoForge calls its mayFly() helper there instead. Exactly one matches.
	@ModifyExpressionValue(method = "causeFallDamage", at = {
		@At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;mayFly()Z")
	})
	private boolean imtweakin$separateFallProtection(boolean mayFly) {
		return mayFly && !((Object) this instanceof ServerPlayer player && GameplayGrants.walkingWithFlight(player));
	}

	@ModifyExpressionValue(method = "addAdditionalSaveData", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/player/Abilities;pack()Lnet/minecraft/world/entity/player/Abilities$Packed;"))
	private Abilities.Packed imtweakin$excludeTemporaryFlight(Abilities.Packed value) {
		return (Object) this instanceof ServerPlayer player ? GameplayGrants.forSave(player, value) : value;
	}
}
