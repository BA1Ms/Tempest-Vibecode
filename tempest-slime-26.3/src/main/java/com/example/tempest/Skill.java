package com.example.tempest;

public enum Skill {
	// title, cooldown ticks, magicules, skill points, column in tree, height in tree, description
	PREDATOR("Predator", 20, 10, 0, 1, 30, "Devour a weak creature or loose items"),
	GREAT_SAGE("Great Sage", 20, 5, 0, 1, -30, "Analyze a target and reveal enemies"),
	WATER_BLADE("Water Blade", 15, 10, 1, 2, -60, "A ranged slash of water"),
	BLACK_FLAME("Black Flame", 60, 25, 2, 2, -18, "A burst of burning flame"),
	BLACK_LIGHTNING("Black Lightning", 100, 40, 3, 3, -18, "Call down a lightning strike"),
	STICKY_STEEL_THREAD("Sticky Steel Thread", 40, 10, 1, 3, 18, "Pull a creature, or pull yourself"),
	SHADOW_MOTION("Shadow Motion", 30, 15, 1, 2, 18, "Blink to where you look"),
	BEELZEBUTH("Beelzebuth", 200, 50, 4, 2, 60, "Devour everything weak nearby"),
	MEGIDDO("Megiddo", 600, 100, 5, 3, -60, "Beams of light strike all enemies");

	final String title;
	final int cooldownTicks;
	final int magicules;
	final int points;
	final int column;
	final int height;
	final String description;

	Skill(String title, int cooldownTicks, int magicules, int points, int column, int height, String description) {
		this.title = title;
		this.cooldownTicks = cooldownTicks;
		this.magicules = magicules;
		this.points = points;
		this.column = column;
		this.height = height;
		this.description = description;
	}

	/** Upgrades in the order they are learned. Tier 1 is the first one. */
	Upgrade[] upgrades() {
		return switch (this) {
			case WATER_BLADE, BLACK_FLAME, BLACK_LIGHTNING, MEGIDDO -> new Upgrade[] {
					Upgrade.DAMAGE, Upgrade.RANGE, Upgrade.DAMAGE, Upgrade.MASTERY, Upgrade.FLOW, Upgrade.DAMAGE};
			default -> new Upgrade[] {
					Upgrade.RANGE, Upgrade.CAPACITY, Upgrade.RANGE, Upgrade.MASTERY, Upgrade.FLOW, Upgrade.CAPACITY};
		};
	}

	/** Skill points needed for a tier, where tier 0 is the skill itself. */
	int cost(int tier) {
		return tier == 0 ? points : tier;
	}

	/** Position of a node in the synced bit mask. */
	long bit(int tier) {
		return 1L << (ordinal() * 7 + tier);
	}

	/** The skill this one branches from, or null for a starting skill. */
	Skill parent() {
		return switch (this) {
			case PREDATOR, GREAT_SAGE -> null;
			case WATER_BLADE, BLACK_FLAME -> GREAT_SAGE;
			case MEGIDDO -> WATER_BLADE;
			case BLACK_LIGHTNING -> BLACK_FLAME;
			case SHADOW_MOTION, BEELZEBUTH -> PREDATOR;
			case STICKY_STEEL_THREAD -> SHADOW_MOTION;
		};
	}
}
