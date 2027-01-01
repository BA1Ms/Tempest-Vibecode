package com.example.tempest;

public enum Upgrade {
	DAMAGE("Damage", "+50% damage"),
	RANGE("Range", "+40% range"),
	MASTERY("Mastery", "40% shorter cooldown and lower magicule cost"),
	CAPACITY("Capacity", "+30 maximum magicules"),
	FLOW("Flow", "Magicules refill faster"),
	LEVEL("Level", "Another level of this bonus");

	final String title;
	final String description;

	Upgrade(String title, String description) {
		this.title = title;
		this.description = description;
	}
}
