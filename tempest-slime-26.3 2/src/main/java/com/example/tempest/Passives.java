package com.example.tempest;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class Passives {
	private record Passive(String trait, Holder<MobEffect> effect, int amplifier) {}

	// trait == null means always active while awake
	private static final List<Passive> ALL = List.of(
			new Passive(null, MobEffects.REGENERATION, 1),      // Ultraspeed Regeneration
			new Passive(null, MobEffects.FIRE_RESISTANCE, 0),   // Thermal resistance
			new Passive(null, MobEffects.WATER_BREATHING, 0),   // No need to breathe
			new Passive(null, MobEffects.NIGHT_VISION, 0),      // Magic Sense
			new Passive(null, MobEffects.SATURATION, 0),        // No need to eat
			new Passive(null, MobEffects.RESISTANCE, 1),        // Demon Lord body
			new Passive("strength", MobEffects.STRENGTH, 1),
			new Passive("speed", MobEffects.SPEED, 1),
			new Passive("jump", MobEffects.JUMP_BOOST, 1));

	static void apply(ServerPlayer player) {
		for (Passive p : ALL) {
			if (p.trait() == null || PowerData.has(player, p.trait())) {
				give(player, p.effect(), 400, p.amplifier());
			}
		}
		player.removeEffect(MobEffects.POISON);
		player.removeEffect(MobEffects.WITHER);
	}

	static void clear(ServerPlayer player) {
		for (Passive p : ALL) player.removeEffect(p.effect());
	}

	static void give(ServerPlayer player, Holder<MobEffect> effect, int ticks, int amplifier) {
		player.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, false, true));
	}
}
