package com.example.tempest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Accelerating flight with sonic booms, trails and crash landings. */
public final class Flight {
	private static final double START = 0.5; // blocks per tick
	private static final double GAIN = 0.015;
	private static final double[] STAGES = {1.0, 1.7, 2.5};
	private static final String[] TRAILS = {"silk", "jet", "ray", "bolt"};

	/** Everything remembered between ticks of one flight. */
	static final class State {
		double speed = START;
		int stage;
		int age;
		Vec3 last;
		Vec3 direction;
	}

	private record Boom(ServerLevel level, Vec3 at, double yaw, double pitch, long start) {}

	private static final List<Boom> BOOMS = new ArrayList<>();

	/** Moves the player one tick. Returns false when a crash ends the flight. */
	static boolean fly(ServerPlayer player, State state) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle();
		Vec3 position = player.position();
		// Range upgrades raise the speed limit: 2.0, then 2.6, then 3.2
		double limit = Math.min(3.2, 2.0 + 1.5 * (PowerData.range(player, Skill.MAGIC_FLIGHT) - 1));
		if (state.direction != null && state.direction.dot(look) < 0.85) {
			state.speed = Math.max(START, state.speed * 0.93); // hard turns bleed speed
		}
		state.direction = look;

		// Something solid just ahead at high speed is a crash
		if (state.speed >= STAGES[0]) {
			HitResult hit = player.pick(state.speed * 1.5 + 1, 1.0F, false);
			if (hit.getType() != HitResult.Type.MISS) {
				crash(player, level, hit.getLocation(), state.speed);
				return false;
			}
		}

		state.speed = Math.min(limit, state.speed + GAIN);
		Vec3 velocity = look.scale(state.speed);
		player.setDeltaMovement(velocity.x, velocity.y, velocity.z);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
		player.resetFallDistance();

		int stage = 0;
		while (stage < STAGES.length && state.speed >= STAGES[stage]) stage++;
		if (stage > state.stage) {
			boom(level, position.add(0, 1, 0), look);
			Keys.flight(player, true, percent(state.speed));
			player.sendOverlayMessage(Component.literal("SONIC BOOM " + "I".repeat(stage)));
		} else if (state.age % 4 == 0) {
			Keys.flight(player, false, percent(state.speed));
		}
		state.stage = stage;

		if (state.age % 2 == 0) {
			trail(player, level, state.last, position, stage);
			state.last = position;
		}
		environment(player, level, position, state.speed);
		if (state.speed >= STAGES[0] && state.age % 5 == 0) strike(player, level, 2.5, 4.0F * state.stage);
		state.age++;
		return true;
	}

	private static int percent(double speed) {
		return (int) (speed / 3.2 * 100);
	}

	/** Two wingtip ribbons and a core that change color with each stage. */
	private static void trail(ServerPlayer player, ServerLevel level, Vec3 from, Vec3 to, int stage) {
		if (from == null) return;
		double yaw = Math.toRadians(player.getYRot());
		Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).scale(1.4);
		Vec3 a = from.add(0, 1.1, 0);
		Vec3 c = to.add(0, 1.1, 0);
		Effects.beam(level, a.add(side), c.add(side), TRAILS[stage], 0.25, 0.25, 12);
		Effects.beam(level, a.subtract(side), c.subtract(side), TRAILS[stage], 0.25, 0.25, 12);
		if (stage >= 2) Effects.beam(level, a, c, TRAILS[stage], 0.9, 0.9, 8);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 2 + stage * 2, 0.3, 0.3, 0.3, 0.02);
	}

	private static void boom(ServerLevel level, Vec3 at, Vec3 direction) {
		double yaw = Math.toDegrees(Math.atan2(-direction.x, direction.z));
		double pitch = -Math.toDegrees(Math.asin(direction.y));
		// Tipped a quarter turn so the ring faces along the flight path
		BOOMS.add(new Boom(level, at, yaw, pitch + 90, level.getServer().getTickCount()));
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 80, 1.2, 1.2, 1.2, 0.25);
		sound(level, "entity.generic.explode", at, 1.6);
		sound(level, "entity.lightning_bolt.thunder", at, 1.9);
	}

	private static void sound(ServerLevel level, String id, Vec3 at, double pitch) {
		Effects.command(level, "playsound minecraft:" + id + " player @a "
				+ (int) at.x + " " + (int) at.y + " " + (int) at.z + " 3 " + pitch);
	}

	/** Grows the shockwave rings over several ticks. */
	static void tick(MinecraftServer server) {
		long now = server.getTickCount();
		BOOMS.removeIf(boom -> {
			long age = now - boom.start();
			if (age < 0 || age > 10) return true;
			if (age % 2 == 0) {
				Effects.disc(boom.level(), boom.at(), boom.yaw(), boom.pitch(), "shock", 3 + age * 1.4, 2);
			}
			return false;
		});
	}

	/** Damages and throws back enemies nearby. */
	private static void strike(ServerPlayer player, ServerLevel level, double radius, float damage) {
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
				e -> e instanceof Enemy && e.isAlive() && !Skills.isPet(e))) {
			Vec3 away = e.position().subtract(player.position()).normalize();
			e.push(away.x * 1.2, 0.5, away.z * 1.2);
			e.hurtServer(level, level.damageSources().playerAttack(player), damage);
		}
	}

	/** Dust or spray kicked up from whatever is below, and torn foliage. */
	private static void environment(ServerPlayer player, ServerLevel level, Vec3 position, double speed) {
		if (speed < STAGES[0]) return;
		for (int down = 1; down <= 6; down++) {
			BlockPos below = BlockPos.containing(position.x, position.y - down, position.z);
			BlockState state = level.getBlockState(below);
			if (state.isAir()) continue;
			if (!state.getFluidState().isEmpty()) {
				level.sendParticles(ParticleTypes.SPLASH, position.x, below.getY() + 1, position.z, 80, 1.5, 0.3, 1.5, 0.5);
			} else {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
						position.x, below.getY() + 1.1, position.z, 35, 1.2, 0.2, 1.2, 0.3);
			}
			break;
		}
		// Changing blocks is opt-in, so builds are safe by default
		if (!PowerData.has(player, "destroy")) return;
		BlockPos center = BlockPos.containing(position.x, position.y + 1, position.z);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
			BlockState state = level.getBlockState(pos);
			boolean plant = !state.isAir() && state.getFluidState().isEmpty() && state.canBeReplaced();
			if (plant || state.is(BlockTags.LEAVES)) level.destroyBlock(pos, false);
		}
	}

	private static void crash(ServerPlayer player, ServerLevel level, Vec3 at, double speed) {
		boom(level, at.add(0, 0.5, 0), new Vec3(0, 1, 0));
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, (int) (speed * 6), 2, 0.5, 2, 0);
		strike(player, level, 3 + speed * 2, (float) (8 * speed));
		if (PowerData.has(player, "destroy")) {
			int radius = speed >= STAGES[1] ? 3 : 2;
			BlockPos center = BlockPos.containing(at.x, at.y, at.z);
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius),
					center.offset(radius, radius, radius))) {
				BlockState state = level.getBlockState(pos);
				float hardness = state.getDestroySpeed(level, pos);
				// Soft natural blocks and plain stone only; chests and the like survive
				if (pos.distSqr(center) <= radius * radius && !state.isAir() && !state.hasBlockEntity()
						&& hardness >= 0 && hardness <= 1.5F && state.getFluidState().isEmpty()) {
					level.destroyBlock(pos, false);
				}
			}
		}
		player.setDeltaMovement(0, 0.3, 0);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
		player.resetFallDistance();
		Keys.flight(player, true, 0);
	}
}
