package com.example.tempest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
		Skill next = all[(selected(player).ordinal() + 1) % all.length];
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
		};
		if (used) READY_AT.put(key, now + skill.cooldownTicks);
	}

	/** The closest living thing under the crosshair, or null. */
	private static LivingEntity aim(ServerPlayer player, ServerLevel level, double range) {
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
		if (best == null) player.sendOverlayMessage(Component.literal("No target"));
		return best;
	}

	private static boolean isPet(LivingEntity e) {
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
		EntityType<?> type = target.getType();
		String trait = null;
		if (type == EntityTypes.ZOMBIE || type == EntityTypes.IRON_GOLEM) trait = "strength";
		if (type == EntityTypes.ENDERMAN || type == EntityTypes.WOLF) trait = "speed";
		if (type == EntityTypes.SPIDER || type == EntityTypes.RABBIT || type == EntityTypes.FROG) trait = "jump";
		if (trait != null && !PowerData.has(player, trait)) {
			PowerData.set(player, trait, true);
			player.sendSystemMessage(Component.literal("Analysis complete. Acquired trait: " + trait));
		}
		player.heal(4.0F);
		player.getFoodData().eat(4, 0.5F);
		target.discard();
	}

	private static boolean predator(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 6);
		if (target == null) return false;
		boolean weakEnough = target.getMaxHealth() <= 20 || target.getHealth() <= target.getMaxHealth() / 2;
		if (!devourable(target) || !weakEnough) {
			player.sendOverlayMessage(Component.literal("Too strong to devour (weaken it first)"));
			return false;
		}
		devour(player, level, target);
		return true;
	}

	private static boolean greatSage(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 32);
		if (target != null) {
			player.sendSystemMessage(Component.literal("Analysis: ")
					.append(target.getName())
					.append(Component.literal(" | HP " + Math.round(target.getHealth()) + "/" + Math.round(target.getMaxHealth())
							+ " | Armor " + target.getArmorValue())));
		}
		for (LivingEntity e : enemiesNear(player, level, 24)) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200));
		}
		return true;
	}

	private static boolean waterBlade(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 24);
		if (target == null) return false;
		line(level, ParticleTypes.SPLASH, player.getEyePosition(), target.getEyePosition());
		target.hurtServer(level, level.damageSources().playerAttack(player), 12.0F);
		return true;
	}

	private static boolean blackFlame(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 20);
		if (target == null) return false;
		List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3),
				e -> e == target || (e instanceof Enemy && !isPet(e)));
		for (LivingEntity e : hit) {
			burst(level, ParticleTypes.SOUL_FIRE_FLAME, e, 40);
			e.igniteForSeconds(8);
			e.hurtServer(level, level.damageSources().playerAttack(player), 10.0F);
		}
		return true;
	}

	private static boolean blackLightning(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 32);
		if (target == null) return false;
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(target.position());
			level.addFreshEntity(bolt);
		}
		burst(level, ParticleTypes.SQUID_INK, target, 60);
		target.hurtServer(level, level.damageSources().playerAttack(player), 20.0F);
		return true;
	}

	private static boolean thread(ServerPlayer player, ServerLevel level) {
		LivingEntity target = aim(player, level, 20);
		if (target == null) return false;
		line(level, ParticleTypes.END_ROD, player.getEyePosition(), target.getEyePosition());
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 4));
		Vec3 pull = player.position().subtract(target.position()).normalize();
		target.push(pull.x, 0.3, pull.z);
		return true;
	}

	private static boolean shadowMotion(ServerPlayer player, ServerLevel level) {
		HitResult hit = player.pick(32, 1.0F, false);
		if (hit.getType() == HitResult.Type.MISS) {
			player.sendOverlayMessage(Component.literal("Look at a block within 32"));
			return false;
		}
		// Step back from the surface, then only move if the body fits there
		Vec3 spot = hit.getLocation().subtract(player.getLookAngle().scale(0.8));
		if (!level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())))) {
			player.sendOverlayMessage(Component.literal("Not enough room there"));
			return false;
		}
		burst(level, ParticleTypes.PORTAL, player, 30);
		player.stopRiding();
		player.teleportTo(spot.x, spot.y, spot.z);
		player.resetFallDistance();
		return true;
	}

	/** Devours weak monsters and loose items nearby. Items go to the Stomach. */
	private static boolean beelzebuth(ServerPlayer player, ServerLevel level) {
		for (LivingEntity e : enemiesNear(player, level, 8)) {
			if (devourable(e)) devour(player, level, e);
		}
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8), ItemEntity::isAlive)) {
			ItemStack rest = player.getEnderChestInventory().addItem(item.getItem().copy());
			if (rest.isEmpty()) item.discard();
			else item.setItem(rest);
		}
		return true;
	}

	private static boolean megiddo(ServerPlayer player, ServerLevel level) {
		List<LivingEntity> targets = enemiesNear(player, level, 24);
		if (targets.isEmpty()) {
			player.sendOverlayMessage(Component.literal("No enemies in sight"));
			return false;
		}
		for (LivingEntity e : targets) {
			line(level, ParticleTypes.END_ROD, e.position().add(0, 12, 0), e.position());
			e.hurtServer(level, level.damageSources().indirectMagic(player, player), 40.0F);
		}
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
