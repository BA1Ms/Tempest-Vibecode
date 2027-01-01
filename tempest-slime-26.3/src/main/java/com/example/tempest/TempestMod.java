package com.example.tempest;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Items;

public class TempestMod implements ModInitializer {
	@Override
	public void onInitialize() {
		PowerData.init();

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rimuru")
					.then(Commands.literal("awaken").executes(TempestMod::awaken))
					.then(Commands.literal("release").executes(TempestMod::release))
					.then(Commands.literal("slime").executes(c -> toggle(c, "slime")))
					.then(Commands.literal("wings").executes(c -> toggle(c, "wings")))
					.then(Commands.literal("stomach").executes(TempestMod::stomach))
					.then(Commands.literal("help").executes(TempestMod::help));
			dispatcher.register(root);
		});

		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!player.getItemInHand(hand).is(Items.SLIME_BALL)) return InteractionResult.PASS;
			if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			if (!PowerData.has(sp, "awake") || sp.isSpectator()) return InteractionResult.PASS;

			if (sp.isShiftKeyDown()) {
				Skill next = Skills.cycle(sp);
				sp.sendOverlayMessage(Component.literal("Skill: " + next.title));
			} else {
				Skills.cast(sp);
			}
			return InteractionResult.SUCCESS;
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!PowerData.has(player, "awake")) continue;
				if (PowerData.has(player, "wings") && !player.getAbilities().mayfly) {
					player.getAbilities().mayfly = true;
					player.onUpdateAbilities();
				}
				if (server.getTickCount() % 40 == 0) Passives.apply(player);
			}
		});

		// Physical Attack Nullification, limited to falls so the game stays playable
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p && PowerData.has(p, "awake") && source.is(DamageTypeTags.IS_FALL)));
	}

	private static int awaken(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		PowerData.set(player, "awake", true);
		Passives.apply(player);
		player.sendSystemMessage(Component.literal("You have awakened. Hold a slime ball: sneak + right-click picks a skill, right-click uses it."));
		return 1;
	}

	private static int release(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (!PowerData.has(player, "awake")) return 0;
		if (PowerData.has(player, "wings")) stopFlying(player);
		setScale(player, 1.0);
		Passives.clear(player);
		// Devoured traits are kept for the next awakening
		PowerData.set(player, "awake", false);
		PowerData.set(player, "wings", false);
		PowerData.set(player, "slime", false);
		player.sendSystemMessage(Component.literal("Powers sealed."));
		return 1;
	}

	private static int toggle(CommandContext<CommandSourceStack> c, String form) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (!requireAwake(player)) return 0;
		boolean on = !PowerData.has(player, form);
		PowerData.set(player, form, on);
		if (form.equals("slime")) setScale(player, on ? 0.4 : 1.0);
		if (form.equals("wings") && !on) stopFlying(player);
		player.sendOverlayMessage(Component.literal(form + (on ? " on" : " off")));
		return 1;
	}

	private static int stomach(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (!requireAwake(player)) return 0;
		player.openMenu(new SimpleMenuProvider(
				(id, inventory, p) -> ChestMenu.threeRows(id, inventory, player.getEnderChestInventory()),
				Component.literal("Stomach")));
		return 1;
	}

	private static int help(CommandContext<CommandSourceStack> c) {
		c.getSource().sendSuccess(() -> Component.literal(
				"/rimuru awaken, release, slime, wings, stomach. Slime ball: sneak + right-click to pick, right-click to cast."), false);
		return 1;
	}

	private static boolean requireAwake(ServerPlayer player) {
		if (PowerData.has(player, "awake")) return true;
		player.sendSystemMessage(Component.literal("Use /rimuru awaken first."));
		return false;
	}

	private static void setScale(ServerPlayer player, double value) {
		AttributeInstance scale = player.getAttribute(Attributes.SCALE);
		if (scale != null) scale.setBaseValue(value);
	}

	private static void stopFlying(ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) return;
		player.getAbilities().mayfly = false;
		player.getAbilities().flying = false;
		player.onUpdateAbilities();
		// Soft landing after the wings fold
		Passives.give(player, MobEffects.SLOW_FALLING, 200, 0);
	}
}
