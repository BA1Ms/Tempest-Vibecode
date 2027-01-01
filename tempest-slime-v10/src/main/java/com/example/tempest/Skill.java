package com.example.tempest;

public enum Skill {
	// title, cooldown ticks, magicules (per second if held), skill points, held, description
	PREDATOR("Predator", 20, 10, 0, false, "Devour a weak creature or loose items"),
	GREAT_SAGE("Great Sage", 20, 5, 0, false, "Analyze a target and reveal enemies"),
	WATER_BLADE("Water Blade", 15, 10, 1, false, "A ranged slash of water"),
	BLACK_FLAME("Black Flame", 60, 25, 2, false, "A burst of burning flame"),
	BLACK_LIGHTNING("Black Lightning", 100, 40, 3, false, "Call down a lightning strike"),
	STICKY_STEEL_THREAD("Sticky Steel Thread", 5, 6, 1, true, "Hold on a block to web swing, tap a creature to pull it"),
	SHADOW_MOTION("Shadow Motion", 30, 15, 1, false, "Blink to where you look"),
	BEELZEBUTH("Beelzebuth", 200, 50, 4, false, "Devour everything weak nearby"),
	MEGIDDO("Megiddo", 600, 100, 5, false, "Beams of light strike all enemies"),
	WATER_JET("Water Jet", 10, 14, 2, true, "Hold to fire a cutting stream"),
	PARALYSIS_BREATH("Paralyzing Breath", 20, 12, 2, true, "Hold to breathe a slowing cloud"),
	BARRIER("Multilayer Barrier", 20, 12, 2, true, "Hold for a shield that repels enemies"),
	MAGIC_FLIGHT("Magic Flight", 5, 4, 3, true, "Hold to fly, building speed to break the sound barrier"),
	RECOVERY("Recovery Potion", 200, 30, 2, false, "Heal yourself and nearby allies"),
	VITALITY("Vitality", 0, 0, 1, false, "+4 health per level"),
	MIGHT("Might", 0, 0, 1, false, "+2 melee damage per level"),
	SWIFTNESS("Swiftness", 0, 0, 1, false, "+8% movement speed per level"),
	LEAP("Leap", 0, 0, 1, false, "Higher jumps per level"),
	TOUGHNESS("Toughness", 0, 0, 1, false, "+3 armor per level");

	final String title;
	final int cooldownTicks;
	final int magicules;
	final int points;
	final boolean held;
	final String description;

	Skill(String title, int cooldownTicks, int magicules, int points, boolean held, String description) {
		this.title = title;
		this.cooldownTicks = cooldownTicks;
		this.magicules = magicules;
		this.points = points;
		this.held = held;
		this.description = description;
	}

	/** Body upgrades are always on and cannot be selected. */
	boolean passive() {
		return this == VITALITY || this == MIGHT || this == SWIFTNESS || this == LEAP || this == TOUGHNESS;
	}

	/** Upgrades in the order they are learned. Tier 1 is the first one. */
	Upgrade[] upgrades() {
		if (passive()) return new Upgrade[] {Upgrade.LEVEL, Upgrade.LEVEL, Upgrade.LEVEL, Upgrade.LEVEL};
		return switch (this) {
			case WATER_BLADE, BLACK_FLAME, BLACK_LIGHTNING, MEGIDDO, WATER_JET, PARALYSIS_BREATH -> new Upgrade[] {
					Upgrade.DAMAGE, Upgrade.RANGE, Upgrade.DAMAGE, Upgrade.MASTERY, Upgrade.FLOW, Upgrade.DAMAGE};
			default -> new Upgrade[] {
					Upgrade.RANGE, Upgrade.CAPACITY, Upgrade.RANGE, Upgrade.MASTERY, Upgrade.FLOW, Upgrade.CAPACITY};
		};
	}

	/** Skill points needed for a tier, where tier 0 is the skill itself. */
	int cost(int tier) {
		return tier == 0 ? points : tier;
	}

	/** The skill this one branches from, or null if it grows from the core. */
	Skill parent() {
		return switch (this) {
			case WATER_BLADE, BLACK_FLAME, BARRIER -> GREAT_SAGE;
			case MEGIDDO, WATER_JET -> WATER_BLADE;
			case BLACK_LIGHTNING, PARALYSIS_BREATH -> BLACK_FLAME;
			case SHADOW_MOTION, BEELZEBUTH, RECOVERY -> PREDATOR;
			case STICKY_STEEL_THREAD, MAGIC_FLIGHT -> SHADOW_MOTION;
			default -> null;
		};
	}
}
