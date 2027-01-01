package com.example.tempest;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Talks to the client: key presses and tree clicks in, magicules and skills out. */
public final class Keys {
	static final int CAST = 0;
	static final int NEXT = 1;
	static final int SYNC = 2;
	static final int UNLOCK = 100;

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(KeyPayload.TYPE, KeyPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KeyPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!PowerData.has(player, "awake") || player.isSpectator() || !player.isAlive()) return;
			int action = payload.action();
			if (action == NEXT) {
				player.sendOverlayMessage(Component.literal("Skill: " + Skills.cycle(player).title));
			} else if (action == CAST) {
				Skills.cast(player);
			} else if (action >= UNLOCK && action < UNLOCK + Skill.values().length) {
				unlock(player, Skill.values()[action - UNLOCK]);
			}
			sync(player);
		});
	}

	private static void unlock(ServerPlayer player, Skill skill) {
		if (PowerData.unlocked(player, skill) || PowerData.points(player) < skill.points) return;
		if (skill.parent() != null && !PowerData.unlocked(player, skill.parent())) return;
		PowerData.setPoints(player, PowerData.points(player) - skill.points);
		PowerData.set(player, "skill:" + skill.name(), true);
		player.sendSystemMessage(Component.literal("Acquired skill: " + skill.title));
	}

	static void sync(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, SyncPayload.TYPE)) return;
		int mask = 0;
		for (Skill s : Skill.values()) {
			if (PowerData.unlocked(player, s)) mask |= 1 << s.ordinal();
		}
		ServerPlayNetworking.send(player, new SyncPayload(PowerData.has(player, "awake"),
				PowerData.magicules(player), PowerData.maxMagicules(player), PowerData.points(player),
				mask, Skills.selected(player).ordinal()));
	}
}
