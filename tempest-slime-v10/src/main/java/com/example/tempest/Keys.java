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
	static final int STOP = 3;
	static final int UNLOCK = 100;

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(KeyPayload.TYPE, KeyPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FlightPayload.TYPE, FlightPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KeyPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!PowerData.has(player, "awake") || player.isSpectator() || !player.isAlive()) return;
			int action = payload.action();
			if (action == STOP) {
				Channels.stop(player);
			} else if (action == NEXT) {
				Channels.stop(player);
				player.sendOverlayMessage(Component.literal("Skill: " + Skills.cycle(player).title));
			} else if (action == CAST) {
				Skills.cast(player);
			} else if (action >= UNLOCK && action < UNLOCK + Skill.values().length * 7) {
				unlock(player, Skill.values()[(action - UNLOCK) / 7], (action - UNLOCK) % 7);
			}
			sync(player);
		});
	}

	private static void unlock(ServerPlayer player, Skill skill, int tier) {
		if (tier > skill.upgrades().length || PowerData.owns(player, skill, tier)) return;
		if (PowerData.points(player) < skill.cost(tier)) return;
		if (tier > 0 && !PowerData.owns(player, skill, tier - 1)) return;
		if (tier == 0 && skill.parent() != null && !PowerData.unlocked(player, skill.parent())) return;
		PowerData.setPoints(player, PowerData.points(player) - skill.cost(tier));
		PowerData.set(player, tier == 0 ? "skill:" + skill.name() : "up:" + skill.name() + ":" + tier, true);
		String name = tier == 0 ? skill.title : skill.title + " " + skill.upgrades()[tier - 1].title;
		player.sendSystemMessage(Component.literal("Acquired: " + name));
	}

	/** Tells the client how fast it is flying, and when to show impact frames. */
	static void flight(ServerPlayer player, boolean impact, int speed) {
		if (!ServerPlayNetworking.canSend(player, FlightPayload.TYPE)) return;
		ServerPlayNetworking.send(player, new FlightPayload(impact && !PowerData.has(player, "noflash"), speed));
	}

	static void sync(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, SyncPayload.TYPE)) return;
		StringBuilder owned = new StringBuilder(",");
		for (Skill s : Skill.values()) {
			for (int tier = 0; tier <= s.upgrades().length; tier++) {
				if (PowerData.owns(player, s, tier)) owned.append(s.name()).append(':').append(tier).append(',');
			}
		}
		ServerPlayNetworking.send(player, new SyncPayload(PowerData.has(player, "awake"),
				PowerData.magicules(player), PowerData.maxMagicules(player), PowerData.points(player),
				owned.toString(), Skills.selected(player).ordinal()));
	}
}
