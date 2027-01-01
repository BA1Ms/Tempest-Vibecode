package com.example.tempest;

public enum Skill {
	// title, cooldown ticks, magicules, skill points, row in tree, branch
	PREDATOR("Predator", 20, 10, 0, 0, 1),
	GREAT_SAGE("Great Sage", 20, 5, 0, 0, 0),
	WATER_BLADE("Water Blade", 15, 10, 1, 1, 0),
	BLACK_FLAME("Black Flame", 60, 25, 2, 2, 0),
	BLACK_LIGHTNING("Black Lightning", 100, 40, 3, 3, 0),
	STICKY_STEEL_THREAD("Sticky Steel Thread", 40, 10, 1, 2, 1),
	SHADOW_MOTION("Shadow Motion", 30, 15, 1, 1, 1),
	BEELZEBUTH("Beelzebuth", 200, 50, 4, 3, 1),
	MEGIDDO("Megiddo", 600, 100, 5, 4, 0);

	final String title;
	final int cooldownTicks;
	final int magicules;
	final int points;
	final int row;
	final int branch;

	Skill(String title, int cooldownTicks, int magicules, int points, int row, int branch) {
		this.title = title;
		this.cooldownTicks = cooldownTicks;
		this.magicules = magicules;
		this.points = points;
		this.row = row;
		this.branch = branch;
	}

	/** The skill directly above this one in its branch, or null for a starting skill. */
	Skill parent() {
		for (Skill s : values()) {
			if (s.branch == branch && s.row == row - 1) return s;
		}
		return null;
	}
}
