package com.example.tempest;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Per-player flags, saved with the world and kept after death. */
public final class PowerData {
	private static final AttachmentType<List<String>> FLAGS = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("tempestslime", "flags"),
			builder -> builder.persistent(Codec.STRING.listOf()).copyOnDeath());

	private static final AttachmentType<Integer> MAGICULES = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("tempestslime", "magicules"),
			builder -> builder.persistent(Codec.INT).copyOnDeath());
	private static final AttachmentType<Integer> POINTS = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("tempestslime", "points"),
			builder -> builder.persistent(Codec.INT).copyOnDeath());

	static boolean unlocked(ServerPlayer player, Skill skill) {
		return skill.points == 0 || has(player, "skill:" + skill.name());
	}

	static int maxMagicules(ServerPlayer player) {
		int max = 100;
		for (Skill s : Skill.values()) {
			if (s.points > 0 && unlocked(player, s)) max += 20;
		}
		return max;
	}

	static int magicules(ServerPlayer player) {
		return Math.min(player.getAttachedOrElse(MAGICULES, 100), maxMagicules(player));
	}

	static void setMagicules(ServerPlayer player, int value) {
		player.setAttached(MAGICULES, Math.max(0, Math.min(value, maxMagicules(player))));
	}

	static int points(ServerPlayer player) {
		return player.getAttachedOrElse(POINTS, 3);
	}

	static void setPoints(ServerPlayer player, int value) {
		player.setAttached(POINTS, value);
	}

	static void init() {
		// Loading this class registers the attachment
	}

	static boolean has(ServerPlayer player, String flag) {
		return player.getAttachedOrElse(FLAGS, List.of()).contains(flag);
	}

	static void set(ServerPlayer player, String flag, boolean on) {
		List<String> flags = new ArrayList<>(player.getAttachedOrElse(FLAGS, List.of()));
		flags.remove(flag);
		if (on) flags.add(flag);
		player.setAttached(FLAGS, List.copyOf(flags));
	}
}
