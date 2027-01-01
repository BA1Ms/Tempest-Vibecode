package com.example.tempest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Skills that keep going while the key is held. */
public final class Channels {
	private static final class Channel {
		Skill skill;
		ServerLevel level;
		Vec3 anchor;
		double rope;
		int age;
	}

	private static final Map<UUID, Channel> ACTIVE = new HashMap<>();

	static boolean active(ServerPlayer player) {
		return ACTIVE.containsKey(player.getUUID());
	}

	static boolean flying(ServerPlayer player) {
		Channel c = ACTIVE.get(player.getUUID());
		return c != null && c.skill == Skill.MAGIC_FLIGHT;
	}

	static void stop(ServerPlayer player) {
		ACTIVE.remove(player.getUUID());
	}

	static void start(ServerPlayer player, Skill skill) {
		if (PowerData.magicules(player) < skill.magicules / 2 + 1) {
			player.sendOverlayMessage(Component.literal("Not enough magicules"));
			return;
		}
		Channel c = new Channel();
		c.skill = skill;
		c.level = player.level();
		if (skill == Skill.STICKY_STEEL_THREAD) {
			HitResult hit = player.pick(48 * PowerData.range(player, skill), 1.0F, false);
			if (hit.getType() == HitResult.Type.MISS) {
				player.sendOverlayMessage(Component.literal("Nothing to attach to"));
				return;
			}
			c.anchor = hit.getLocation();
			c.rope = c.anchor.distanceTo(player.position()) * 0.9;
		}
		ACTIVE.put(player.getUUID(), c);
	}

	static void tick(MinecraftServer server) {
		ACTIVE.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Channel c = entry.getValue();
			if (player == null || !player.isAlive() || player.isSpectator() || player.level() != c.level
					|| !PowerData.has(player, "awake") || Skills.selected(player) != c.skill) return true;
			if (c.age % 10 == 0) {
				int cost = (int) Math.ceil(c.skill.magicules * PowerData.mastery(player, c.skill) / 2);
				if (PowerData.magicules(player) < cost) return true;
				PowerData.setMagicules(player, PowerData.magicules(player) - cost);
				Keys.sync(player);
			}
			run(player, c);
			c.age++;
			return false;
		});
	}

	private static void run(ServerPlayer player, Channel c) {
		ServerLevel level = c.level;
		double r = PowerData.range(player, c.skill);
		float d = PowerData.damage(player, c.skill);
		Vec3 look = player.getLookAngle();
		Vec3 mouth = player.getEyePosition().add(look.scale(0.6)).add(0, -0.25, 0);
		switch (c.skill) {
			case WATER_JET -> {
				LivingEntity target = Skills.aim(player, level, 20 * r);
				Vec3 end = target != null ? target.position().add(0, target.getBbHeight() / 2, 0)
						: player.pick(20 * r, 1.0F, false).getLocation();
				if (c.age % 2 == 0) {
					double w = 0.25 + 0.08 * Math.sin(c.age * 0.9);
					Effects.beam(level, mouth, end, "minecraft:blue_stained_glass", w, w, 2);
					Effects.beam(level, mouth, end, "minecraft:white_concrete", 0.07, 0.07, 2);
					level.sendParticles(ParticleTypes.SPLASH, end.x, end.y, end.z, 15, 0.3, 0.3, 0.3, 0.1);
				}
				if (target != null && c.age % 10 == 0) {
					target.hurtServer(level, level.damageSources().playerAttack(player), 5.0F * d);
				}
			}
			case PARALYSIS_BREATH -> {
				for (int i = 1; i <= 5; i++) {
					Vec3 p = mouth.add(look.scale(i * 1.4 * r));
					level.sendParticles(ParticleTypes.SNEEZE, p.x, p.y, p.z, 4, 0.15 * i, 0.15 * i, 0.15 * i, 0.01);
					if (c.age % 6 == 0) Effects.ring(level, p, 0.25 * i, "minecraft:lime_stained_glass", c.age * 0.1, 6);
				}
				if (c.age % 10 != 0) return;
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8 * r),
						e -> e instanceof Enemy && e.isAlive() && player.hasLineOfSight(e)
								&& e.position().subtract(player.position()).normalize().dot(look) > 0.7)) {
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 5));
					e.hurtServer(level, level.damageSources().playerAttack(player), 3.0F * d);
				}
			}
			case BARRIER -> {
				double radius = 2.2 * r;
				Vec3 middle = player.position().add(0, 1, 0);
				if (c.age % 3 == 0) {
					for (int i = -1; i <= 1; i++) {
						Effects.ring(level, middle.add(0, i * 0.9, 0), i == 0 ? radius : radius * 0.75,
								"minecraft:cyan_stained_glass", c.age * 0.12 * (i == 0 ? 1 : -1), 3);
					}
				}
				Passives.give(player, MobEffects.RESISTANCE, 10, 3);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
						e -> e instanceof Enemy && e.isAlive() && !Skills.isPet(e))) {
					Vec3 away = e.position().subtract(player.position()).normalize();
					e.push(away.x * 0.25, 0.05, away.z * 0.25);
				}
			}
			case MAGIC_FLIGHT -> {
				launch(player, look.scale(0.6 * r));
				Vec3 back = player.position().add(0, 0.3, 0);
				level.sendParticles(ParticleTypes.END_ROD, back.x, back.y, back.z, 2, 0.2, 0.1, 0.2, 0.01);
			}
			case STICKY_STEEL_THREAD -> swing(player, c, look);
			default -> { }
		}
	}

	/** A pendulum: the rope cancels any movement that would stretch it. */
	private static void swing(ServerPlayer player, Channel c, Vec3 look) {
		Vec3 toAnchor = c.anchor.subtract(player.position().add(0, 1, 0));
		double distance = toAnchor.length();
		if (c.age % 2 == 0) {
			Effects.beam(c.level, player.position().add(0, 1.2, 0), c.anchor, "minecraft:white_concrete", 0.07, 0.07, 2);
		}
		player.resetFallDistance();
		c.rope = Math.max(2.0, c.rope - 0.08);
		if (distance < c.rope || distance < 0.1) return;
		Vec3 inward = toAnchor.scale(1 / distance);
		Vec3 velocity = player.getKnownMovement();
		double outward = -velocity.dot(inward);
		if (outward > 0) velocity = velocity.add(inward.scale(outward));
		velocity = velocity.add(inward.scale(Math.min(0.6, (distance - c.rope) * 0.15))).add(look.scale(0.05));
		if (velocity.length() > 2.0) velocity = velocity.normalize().scale(2.0);
		launch(player, velocity);
	}

	private static void launch(ServerPlayer player, Vec3 velocity) {
		player.setDeltaMovement(velocity.x, velocity.y, velocity.z);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
		player.resetFallDistance();
	}
}
