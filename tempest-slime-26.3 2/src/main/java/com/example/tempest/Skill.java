package com.example.tempest;

public enum Skill {
	PREDATOR("Predator", 20),
	GREAT_SAGE("Great Sage", 20),
	WATER_BLADE("Water Blade", 15),
	BLACK_FLAME("Black Flame", 60),
	BLACK_LIGHTNING("Black Lightning", 100),
	STICKY_STEEL_THREAD("Sticky Steel Thread", 40),
	SHADOW_MOTION("Shadow Motion", 30),
	BEELZEBUTH("Beelzebuth", 200),
	MEGIDDO("Megiddo", 600);

	final String title;
	final int cooldownTicks;

	Skill(String title, int cooldownTicks) {
		this.title = title;
		this.cooldownTicks = cooldownTicks;
	}
}
