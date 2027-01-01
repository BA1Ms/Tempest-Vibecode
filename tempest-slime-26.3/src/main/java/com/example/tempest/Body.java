package com.example.tempest;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The always-on body upgrades. */
public final class Body {
	static void apply(ServerPlayer player) {
		boolean awake = PowerData.has(player, "awake");
		set(player, Attributes.MAX_HEALTH, 20, 4, awake, Skill.VITALITY);
		set(player, Attributes.ATTACK_DAMAGE, 1, 2, awake, Skill.MIGHT);
		set(player, Attributes.MOVEMENT_SPEED, 0.1, 0.008, awake, Skill.SWIFTNESS);
		set(player, Attributes.JUMP_STRENGTH, 0.42, 0.07, awake, Skill.LEAP);
		set(player, Attributes.ARMOR, 0, 3, awake, Skill.TOUGHNESS);
	}

	private static void set(ServerPlayer player, Holder<Attribute> attribute, double normal, double perLevel,
			boolean awake, Skill skill) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) return;
		double value = normal + (awake ? perLevel * PowerData.level(player, skill) : 0);
		if (instance.getBaseValue() != value) instance.setBaseValue(value);
		if (attribute == Attributes.MAX_HEALTH && player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}
}
