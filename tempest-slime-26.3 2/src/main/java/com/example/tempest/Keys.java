package com.example.tempest;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Receives the key presses sent by the client. */
public final class Keys {
	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(KeyPayload.TYPE, KeyPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KeyPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!PowerData.has(player, "awake") || player.isSpectator() || !player.isAlive()) return;
			if (payload.next()) {
				player.sendOverlayMessage(Component.literal("Skill: " + Skills.cycle(player).title));
			} else {
				Skills.cast(player);
			}
		});
	}
}
