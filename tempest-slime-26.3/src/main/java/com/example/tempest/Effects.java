package com.example.tempest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Solid 3D shapes made from block display entities. */
public final class Effects {
	private record Fx(String tag, long expires) {}

	private static final List<Fx> ACTIVE = new ArrayList<>();
	private static final Set<UUID> SLIMES = new HashSet<>();
	private static int counter;

	private static void run(ServerLevel level, String command) {
		MinecraftServer server = level.getServer();
		server.getCommands().performPrefixedCommand(
				server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
	}

	/** One box: offset and size are in blocks, relative to the entity's facing. */
	private static void box(ServerLevel level, Vec3 at, float yaw, float pitch, String block,
			double ox, double oy, double oz, double sx, double sy, double sz, String tags) {
		run(level, String.format(Locale.ROOT,
				"summon minecraft:block_display %.3f %.3f %.3f {block_state:\"%s\",Rotation:[%.2ff,%.2ff],"
						+ "transformation:{translation:[%.3ff,%.3ff,%.3ff],scale:[%.3ff,%.3ff,%.3ff],"
						+ "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]},"
						+ "brightness:{sky:15,block:15},teleport_duration:2,Tags:[%s]}",
				at.x, at.y, at.z, block, yaw, pitch, ox, oy, oz, sx, sy, sz, tags));
	}

	private static String temporary(ServerLevel level, int ticks) {
		String tag = "tfx_" + (counter++);
		ACTIVE.add(new Fx(tag, level.getServer().getTickCount() + ticks));
		return "\"tempest_fx\",\"" + tag + "\"";
	}

	/** A solid bar stretching from one point to another. */
	static void beam(ServerLevel level, Vec3 from, Vec3 to, String block, double width, double height, int ticks) {
		Vec3 d = to.subtract(from);
		double length = d.length();
		if (length < 0.1) return;
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.asin(d.y / length));
		box(level, from, yaw, pitch, block, -width / 2, -height / 2, 0, width, height, length, temporary(level, ticks));
	}

	/** Several cubes turned at different angles, like an exploding crystal. */
	static void burst(ServerLevel level, Vec3 at, String block, double size, int ticks) {
		String tags = temporary(level, ticks);
		for (int i = 0; i < 4; i++) {
			double s = size * (1.0 - i * 0.18);
			box(level, at, i * 37.0F, i * 29.0F - 40.0F, block, -s / 2, -s / 2, -s / 2, s, s, s, tags);
		}
	}

	static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		ServerLevel overworld = server.overworld();
		ACTIVE.removeIf(fx -> {
			// The upper bound clears entries left over from a previous world
			if (fx.expires() > now && fx.expires() - now < 200) return false;
			run(overworld, "kill @e[tag=" + fx.tag() + "]");
			return true;
		});

		Set<UUID> wanted = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive() || player.isSpectator() || !PowerData.has(player, "awake")
					|| !PowerData.has(player, "slime")) continue;
			UUID id = player.getUUID();
			wanted.add(id);
			String tag = "tslime_" + id.toString().replace("-", "");
			ServerLevel level = player.level();
			Vec3 at = player.position();
			float yaw = player.getYRot();
			if (SLIMES.add(id)) {
				run(level, "kill @e[tag=" + tag + "]");
				String tags = "\"tempest_slime\",\"" + tag + "\"";
				box(level, at, yaw, 0, "minecraft:light_blue_stained_glass", -0.35, 0, -0.35, 0.7, 0.55, 0.7, tags);
				box(level, at, yaw, 0, "minecraft:light_blue_concrete", -0.18, 0.08, -0.18, 0.36, 0.3, 0.36, tags);
				box(level, at, yaw, 0, "minecraft:black_concrete", -0.2, 0.3, 0.33, 0.09, 0.09, 0.03, tags);
				box(level, at, yaw, 0, "minecraft:black_concrete", 0.11, 0.3, 0.33, 0.09, 0.09, 0.03, tags);
			}
			run(level, String.format(Locale.ROOT, "tp @e[tag=%s] %.3f %.3f %.3f %.2f 0", tag, at.x, at.y, at.z, yaw));
			Passives.give(player, MobEffects.INVISIBILITY, 10, 0);
			AttributeInstance scale = player.getAttribute(Attributes.SCALE);
			if (scale != null && scale.getBaseValue() != 0.4) scale.setBaseValue(0.4);
		}

		SLIMES.removeIf(id -> {
			if (wanted.contains(id)) return false;
			run(overworld, "kill @e[tag=tslime_" + id.toString().replace("-", "") + "]");
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) player.removeEffect(MobEffects.INVISIBILITY);
			return true;
		});
	}
}
