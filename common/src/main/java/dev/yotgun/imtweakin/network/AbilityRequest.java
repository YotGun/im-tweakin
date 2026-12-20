package dev.yotgun.imtweakin.network;

import dev.yotgun.imtweakin.ImTweakin;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Desired state only. No player identifier or permission is accepted from the client. */
public record AbilityRequest(boolean flight, boolean noFall, boolean allowMace) implements CustomPacketPayload {
	public static final Type<AbilityRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "abilities_v1"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AbilityRequest> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, AbilityRequest::flight, ByteBufCodecs.BOOL, AbilityRequest::noFall,
		ByteBufCodecs.BOOL, AbilityRequest::allowMace, AbilityRequest::new);

	@Override
	public Type<AbilityRequest> type() {
		return TYPE;
	}
}
