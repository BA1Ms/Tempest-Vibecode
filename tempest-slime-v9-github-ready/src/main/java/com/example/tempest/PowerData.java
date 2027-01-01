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

	static boolean owns(ServerPlayer player, Skill skill, int tier) {
		return tier == 0 ? unlocked(player, skill) : has(player, "up:" + skill.name() + ":" + tier);
	}

	private static int count(ServerPlayer player, Skill skill, Upgrade kind) {
		int count = 0;
		Upgrade[] upgrades = skill.upgrades();
		for (int i = 0; i < upgrades.length; i++) {
			if (upgrades[i] == kind && owns(player, skill, i + 1)) count++;
		}
		return count;
	}

	static float damage(ServerPlayer player, Skill skill) {
		return 1.0F + 0.5F * count(player, skill, Upgrade.DAMAGE);
	}

	static double range(ServerPlayer player, Skill skill) {
		return 1.0 + 0.4 * count(player, skill, Upgrade.RANGE);
	}

	/** Multiplier for cooldown and magicule cost. */
	static double mastery(ServerPlayer player, Skill skill) {
		return count(player, skill, Upgrade.MASTERY) > 0 ? 0.6 : 1.0;
	}

	static int maxMagicules(ServerPlayer player) {
		int max = 100;
		for (Skill s : Skill.values()) {
			if (s.points > 0 && unlocked(player, s)) max += 20;
		}
		for (Skill s : Skill.values()) max += 30 * count(player, s, Upgrade.CAPACITY);
		return max;
	}

	static int level(ServerPlayer player, Skill skill) {
		return unlocked(player, skill) ? 1 + count(player, skill, Upgrade.LEVEL) : 0;
	}

	static int regen(ServerPlayer player) {
		int regen = 4;
		for (Skill s : Skill.values()) regen += count(player, s, Upgrade.FLOW);
		return regen;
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
