package dev.yotgun.imtweakin.network;

import dev.yotgun.imtweakin.ImTweakin;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server to client: the cheat modules this server allows. Sent when a player joins and again whenever an operator
 * changes the list. A server without the mod never sends it, so there nothing is allowed.
 *
 * @param protocol {@link #PROTOCOL} on the sending side, so a future format change can be told apart
 * @param allowed  module ids; ids the client doesn't know are ignored
 */
public record CheatPermissionsPayload(int protocol, List<String> allowed) implements CustomPacketPayload {
	public static final int PROTOCOL = 1;
	public static final Type<CheatPermissionsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "cheat_permissions"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CheatPermissionsPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, CheatPermissionsPayload::protocol,
		ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(256)), CheatPermissionsPayload::allowed,
		CheatPermissionsPayload::new
	);

	public CheatPermissionsPayload(final List<String> allowed) {
		this(PROTOCOL, allowed);
	}

	@Override
	public Type<CheatPermissionsPayload> type() {
		return TYPE;
	}
}
