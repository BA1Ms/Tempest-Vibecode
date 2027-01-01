package com.example.tempest;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SyncPayload(boolean awake, int magicules, int max, int points, String unlocked, int selected)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("tempestslime", "sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SyncPayload::awake,
			ByteBufCodecs.VAR_INT, SyncPayload::magicules,
			ByteBufCodecs.VAR_INT, SyncPayload::max,
			ByteBufCodecs.VAR_INT, SyncPayload::points,
			ByteBufCodecs.STRING_UTF8, SyncPayload::unlocked,
			ByteBufCodecs.VAR_INT, SyncPayload::selected,
			SyncPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
