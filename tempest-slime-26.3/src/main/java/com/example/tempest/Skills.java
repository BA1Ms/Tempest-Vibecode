package com.example.tempest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Skills {
	private static final Map<UUID, Skill> SELECTED = new HashMap<>();
	private static final Map<String, Long> READY_AT = new HashMap<>();

	static Skill selected(ServerPlayer player) {
		return SELECTED.getOrDefault(player.getUUID(), Skill.PREDATOR);
	}

	static Skill cycle(ServerPlayer player) {
		Skill[] all = Skill.values();
		int i = selected(player).ordinal();
		int step = player.isShiftKeyDown() ? all.length - 1 : 1; // sneak to go backwards
		Skill next;
		do {
			i = (i + step) % all.length;
			next = all[i];
		} while (next.passive() || !PowerData.unlocked(player, next));
		SELECTED.put(player.getUUID(), next);
		return next;
	}

	static void cast(ServerPlayer player) {
		Skill skill = selected(player);
		ServerLevel level = player.level();
		long now = level.getGameTime();
		String key = player.getUUID() + skill.name();
		long wait = READY_AT.getOrDefault(key, 0L) - now;
		// The upper bound stops a stale entry from another world locking the skill
		if (wait > 0 && wait <= skill.cooldownTicks) {
			player.sendOverlayMessage(Component.literal(skill.title + ": " + (wait / 20 + 1) + "s"));
			return;
		}

		if (!PowerData.unlocked(player, skill) || skill.passive()) return;
		// Held skills run every tick, except a thread tapped on a creature
		if (skill.held && !(skill == Skill.STICKY_STEEL_THREAD
				&& aim(player, player.level(), 20 * PowerData.range(player, skill)) != null)) {
			Channels.start(player, skill);
			return;
		}
		int cost = (int) Math.round(skill.magicules * PowerData.mastery(player, skill));
		int cooldown = (int) Math.round(skill.cooldownTicks * PowerData.mastery(player, skill));
		if (PowerData.magicules(player) < cost) {
			player.sendOverlayMessage(Component.literal("Not enough magicules"));
			return;
		}

		boolean used = switch (skill) {
			case PREDATOR -> predator(player, level);
			case GREAT_SAGE -> greatSage(player, level);
			case WATER_BLADE -> waterBlade(player, level);
			case BLACK_FLAME -> blackFlame(player, level);
			case BLACK_LIGHTNING -> blackLightning(player, level);
			case STICKY_STEEL_THREAD -> thread(player, level);
			case SHADOW_MOTION -> shadowMotion(player, level);
			case BEELZEBUTH -> beelzebuth(player, level);
			case MEGIDDO -> megiddo(player, level);
			case RECOVERY -> recovery(player, level);
			default -> false;
		};
		if (used) {
			READY_AT.put(key, now + cooldown);
			PowerData.setMagicules(player, PowerData.magicules(player) - cost);
		}
	}

	/** The closest living thing under the crosshair, or null. */
	static LivingEntity aim(ServerPlayer player, ServerLevel level, double range) {
		Vec3 start = player.getEyePosition();
		Vec3 end = start.add(player.getLookAngle().scale(range));
		LivingEntity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(range),
				e -> e != player && e.isAlive() && !(e instanceof ArmorStand) && !isPet(e))) {
			var hit = e.getBoundingBox().inflate(0.3).clip(start, end);
			if (hit.isEmpty() || !player.hasLineOfSight(e)) continue;
			double distance = start.distanceToSqr(hit.get());
			if (distance < bestDistance) {
				best = e;
				bestDistance = distance;
			}
		}
		return best;
	}

	static boolean isPet(LivingEntity e) {
		return e instanceof OwnableEntity owned && owned.getOwnerReference() != null;
	}

	private static List<LivingEntity> enemiesNear(ServerPlayer player, ServerLevel level, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
				e -> e instanceof Enemy && e.isAlive() && !isPet(e) && player.hasLineOfSight(e));
	}

	private static boolean devourable(LivingEntity e) {
		return !(e instanceof Player) && !(e instanceof ArmorStand) && !isPet(e) && e.getMaxHealth() <= 100;
	}

	private static void devour(ServerPlayer player, ServerLevel level, LivingEntity target) {
		burst(level, ParticleTypes.PORTAL, target, 40);
		Effects.burst(level, target.position().add(0, target.getBbHeight() / 2, 0), "minecraft:purple_stained_glass", 1.0, 8);
		EntityType<?> type = target.getType();
		String trait = null;
		if (type == EntityTypes.ZOMBIE || type == EntityTypes.IRON_GOLEM) trait = "strength";
		if (type == EntityTypes.ENDERMAN || type == EntityTypes.WOLF) trait = "speed";
		if (type == EntityTypes.SPIDER || type == EntityTypes.RABBIT || type == EntityTypes.FROG) trait = "jump";
		if (trait != null && !PowerData.has(player, trait)) {
			PowerData.set(player, trait, true);
			player.sendSystemMessage(Component.literal("Analysis complete. Acquired trait: " + trait));
		}
		PowerData.setPoints(player, PowerData.points(player) + 1 + (int) (target.getMaxHealth() / 20));
		player.heal(4.0F);
		player.getFoodData().eat(4, 0.5F);
		target.discard();
	}

	private static boolean predator(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.PREDATOR);
		LivingEntity target = aim(player, level, 6 * r);
		// With nothing in the crosshair, swallow loose items instead
		if (target == null) return swallowItems(player, level, 4 * r);
		boolean weakEnough = target.getMaxHealth() <= 20 || target.getHealth() <= target.getMaxHealth() / 2;
		if (!devourable(target) || !weakEnough) {
			player.sendOverlayMessage(Component.literal("Too strong to devour (weaken it first)"));
			return false;
		}
		devour(player, level, target);
		return true;
	}

	private static boolean greatSage(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.GREAT_SAGE);
		LivingEntity target = aim(player, level, 32 * r);
		if (target != null) {
			player.sendSystemMessage(Component.literal("Analysis: ")
					.append(target.getName())
					.append(Component.literal(" | HP " + Math.round(target.getHealth()) + "/" + Math.round(target.getMaxHealth())
							+ " | Armor " + target.getArmorValue())));
		}
		for (LivingEntity e : enemiesNear(player, level, 24 * r)) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200));
		}
		return true;
	}

	/** The aimed creature's middle, or else the block or empty air being looked at. */
	private static Vec3 aimPoint(ServerPlayer player, LivingEntity target, double range) {
		if (target != null) return target.position().add(0, target.getBbHeight() / 2, 0);
		return player.pick(range, 1.0F, false).getLocation();
	}

	/** Enemies around a point, plus whatever was aimed at. */
	private static List<LivingEntity> around(ServerLevel level, Vec3 point, double radius, LivingEntity target) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(radius),
				e -> e.isAlive() && (e == target || (e instanceof Enemy && !isPet(e))));
	}

	private static void cloud(ServerLevel level, ParticleOptions particle, Vec3 at, int count) {
		level.sendParticles(particle, at.x, at.y, at.z, count, 0.8, 0.8, 0.8, 0.05);
	}

	private static boolean waterBlade(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.WATER_BLADE);
		float d = PowerData.damage(player, Skill.WATER_BLADE);
		LivingEntity target = aim(player, level, 24 * r);
		line(level, ParticleTypes.SPLASH, player.getEyePosition(), aimPoint(player, target, 24 * r));
		Effects.beam(level, player.getEyePosition().add(0, -0.3, 0), aimPoint(player, target, 24 * r),
				"minecraft:light_blue_stained_glass", 1.2, 0.12, 8);
		Effects.beam(level, player.getEyePosition().add(0, -0.3, 0), aimPoint(player, target, 24 * r),
				"minecraft:white_concrete", 0.5, 0.04, 8);
		Effects.ring(level, aimPoint(player, target, 24 * r), 0.8, "minecraft:light_blue_stained_glass", 0.4, 8);
		if (target != null) target.hurtServer(level, level.damageSources().playerAttack(player), 12.0F * d);
		return true;
	}

	private static boolean blackFlame(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.BLACK_FLAME);
		float d = PowerData.damage(player, Skill.BLACK_FLAME);
		LivingEntity target = aim(player, level, 20 * r);
		Vec3 point = aimPoint(player, target, 20 * r);
		line(level, ParticleTypes.SOUL_FIRE_FLAME, player.getEyePosition().add(0, -0.3, 0), point);
		cloud(level, ParticleTypes.SOUL_FIRE_FLAME, point, 120);
		Effects.burst(level, point, "minecraft:black_stained_glass", 2.4 * r, 20);
		Effects.burst(level, point, "minecraft:purple_stained_glass", 1.4 * r, 20);
		Effects.ring(level, point, 3 * r, "minecraft:purple_stained_glass", 0, 20);
		Effects.ring(level, point, 2 * r, "minecraft:black_concrete", 0.8, 20);
		for (LivingEntity e : around(level, point, 3 * r, target)) {
			e.igniteForSeconds(8);
			e.hurtServer(level, level.damageSources().playerAttack(player), 10.0F * d);
		}
		return true;
	}

	private static boolean blackLightning(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.BLACK_LIGHTNING);
		float d = PowerData.damage(player, Skill.BLACK_LIGHTNING);
		LivingEntity target = aim(player, level, 32 * r);
		Vec3 point = aimPoint(player, target, 32 * r);
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(target != null ? target.position() : point);
			level.addFreshEntity(bolt);
		}
		cloud(level, ParticleTypes.SQUID_INK, point, 60);
		Effects.beam(level, point.add(0, 14, 0), point, "minecraft:black_concrete", 0.4, 0.4, 10);
		Effects.beam(level, point.add(0, 14, 0), point, "minecraft:purple_stained_glass", 0.9, 0.9, 10);
		Effects.ring(level, point.add(0, 0.2, 0), 2.5 * r, "minecraft:purple_stained_glass", 0, 12);
		for (LivingEntity e : around(level, point, 2 * r, target)) {
			e.hurtServer(level, level.damageSources().playerAttack(player), 20.0F * d);
		}
		return true;
	}

	/** Pulls a creature to you, or pulls you to a block. */
	private static boolean thread(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.STICKY_STEEL_THREAD);
		LivingEntity target = aim(player, level, 20 * r);
		if (target != null) {
			line(level, ParticleTypes.END_ROD, player.getEyePosition(), target.getEyePosition());
			Effects.beam(level, player.getEyePosition().add(0, -0.3, 0), target.getEyePosition(),
					"minecraft:white_concrete", 0.06, 0.06, 12);
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 4));
			Vec3 pull = player.position().subtract(target.position()).normalize();
			target.push(pull.x, 0.3, pull.z);
			if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
			return true;
		}
		HitResult hit = player.pick(24 * r, 1.0F, false);
		if (hit.getType() == HitResult.Type.MISS) {
			player.sendOverlayMessage(Component.literal("Nothing to attach to"));
			return false;
		}
		line(level, ParticleTypes.END_ROD, player.getEyePosition(), hit.getLocation());
		Effects.beam(level, player.getEyePosition().add(0, -0.3, 0), hit.getLocation(),
				"minecraft:white_concrete", 0.06, 0.06, 12);
		Vec3 pull = hit.getLocation().subtract(player.position()).normalize().scale(1.5);
		player.setDeltaMovement(pull.x, pull.y + 0.3, pull.z);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
		Passives.give(player, MobEffects.SLOW_FALLING, 60, 0);
		return true;
	}

	private static boolean shadowMotion(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.SHADOW_MOTION);
		HitResult hit = player.pick(32 * r, 1.0F, false);
		// Step back from the surface, then only move if the body fits there
		Vec3 spot = hit.getLocation().subtract(player.getLookAngle().scale(0.8));
		if (!level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())))) {
			player.sendOverlayMessage(Component.literal("Not enough room there"));
			return false;
		}
		burst(level, ParticleTypes.PORTAL, player, 30);
		Effects.burst(level, player.position().add(0, 1, 0), "minecraft:black_stained_glass", 1.2, 8);
		player.stopRiding();
		player.teleportTo(spot.x, spot.y, spot.z);
		player.resetFallDistance();
		return true;
	}

	/** Devours weak monsters and loose items nearby. Items go to the Stomach. */
	private static boolean beelzebuth(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.BEELZEBUTH);
		for (LivingEntity e : enemiesNear(player, level, 8 * r)) {
			if (devourable(e)) devour(player, level, e);
		}
		swallowItems(player, level, 8 * r);
		return true;
	}

	private static boolean swallowItems(ServerPlayer player, ServerLevel level, double radius) {
		List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class,
				player.getBoundingBox().inflate(radius), ItemEntity::isAlive);
		if (items.isEmpty()) {
			player.sendOverlayMessage(Component.literal("Nothing to devour"));
			return false;
		}
		for (ItemEntity item : items) {
			ItemStack rest = player.getEnderChestInventory().addItem(item.getItem().copy());
			if (rest.isEmpty()) item.discard();
			else item.setItem(rest);
		}
		return true;
	}

	private static boolean megiddo(ServerPlayer player, ServerLevel level) {
		double r = PowerData.range(player, Skill.MEGIDDO);
		float d = PowerData.damage(player, Skill.MEGIDDO);
		Vec3 point = player.pick(32 * r, 1.0F, false).getLocation();
		for (int i = -2; i <= 2; i++) {
			Vec3 spot = point.add(i * 1.5, 0, (i * i % 3) - 1);
			line(level, ParticleTypes.END_ROD, spot.add(0, 12, 0), spot);
			Effects.beam(level, spot.add(0, 12, 0), spot, "minecraft:white_stained_glass", 0.35, 0.35, 15);
			Effects.ring(level, spot.add(0, 0.2, 0), 0.8, "minecraft:yellow_stained_glass", 0, 15);
		}
		for (LivingEntity e : enemiesNear(player, level, 24 * r)) {
			line(level, ParticleTypes.END_ROD, e.position().add(0, 12, 0), e.position());
			Effects.beam(level, e.position().add(0, 12, 0), e.position(), "minecraft:yellow_stained_glass", 0.5, 0.5, 15);
			e.hurtServer(level, level.damageSources().indirectMagic(player, player), 40.0F * d);
		}
		return true;
	}

	private static boolean recovery(ServerPlayer player, ServerLevel level) {
		double radius = 5 * PowerData.range(player, Skill.RECOVERY);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
				e -> e == player || e instanceof Player || isPet(e))) {
			e.heal(10.0F);
			burst(level, ParticleTypes.HEART, e, 8);
		}
		Effects.ring(level, player.position().add(0, 0.2, 0), radius, "minecraft:lime_stained_glass", 0, 20);
		return true;
	}

	private static void burst(ServerLevel level, ParticleOptions particle, LivingEntity at, int count) {
		level.sendParticles(particle, at.getX(), at.getY() + at.getBbHeight() / 2, at.getZ(), count, 0.4, 0.6, 0.4, 0.05);
	}

	private static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to) {
		Vec3 step = to.subtract(from);
		int points = (int) (step.length() * 3) + 1;
		for (int i = 0; i <= points; i++) {
			Vec3 p = from.add(step.scale((double) i / points));
			level.sendParticles(particle, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}
}
