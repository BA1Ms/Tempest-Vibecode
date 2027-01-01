package com.example.tempest;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;

public class TempestMod implements ModInitializer {
	@Override
	public void onInitialize() {
		PowerData.init();
		ModItems.init();
		Keys.init();

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rimuru")
					.then(Commands.literal("awaken").executes(TempestMod::awaken))
					.then(Commands.literal("release").executes(TempestMod::release))
					.then(Commands.literal("slime").executes(c -> toggle(c, "slime")))
					.then(Commands.literal("wings").executes(c -> toggle(c, "wings")))
					.then(Commands.literal("stomach").executes(TempestMod::stomach))
					.then(Commands.literal("points")
							.then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
									.executes(TempestMod::points)))
					.then(Commands.literal("flashes").executes(c -> option(c, "noflash", "Impact flashes", true)))
					.then(Commands.literal("destruction").executes(c -> option(c, "destroy", "Flight destruction", false)))
					.then(Commands.literal("help").executes(TempestMod::help));
			dispatcher.register(root);
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Effects.tick(server);
			Channels.tick(server);
			Flight.tick(server);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (server.getTickCount() % 10 == 0) {
					Body.apply(player);
					if (PowerData.has(player, "awake") && !Channels.active(player)) PowerData.setMagicules(player, PowerData.magicules(player) + PowerData.regen(player));
					Keys.sync(player);
				}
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
		becomeRimuru(player);
		return 1;
	}

	static void becomeRimuru(ServerPlayer player) {
		PowerData.set(player, "awake", true);
		Passives.apply(player);
		player.sendSystemMessage(Component.literal("You have become Rimuru. R uses a skill, V changes skill, K opens the skill tree."));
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

	/** Flips a saved setting. Inverted flags are stored as "turned off". */
	private static int option(CommandContext<CommandSourceStack> c, String flag, String name, boolean inverted)
			throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		boolean set = !PowerData.has(player, flag);
		PowerData.set(player, flag, set);
		player.sendSystemMessage(Component.literal(name + (set != inverted ? " on" : " off")));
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

	/** Cheat: adds skill points. */
	private static int points(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		int amount = IntegerArgumentType.getInteger(c, "amount");
		PowerData.setPoints(player, PowerData.points(player) + amount);
		Keys.sync(player);
		player.sendSystemMessage(Component.literal("Added " + amount + " skill points."));
		return 1;
	}

	private static int help(CommandContext<CommandSourceStack> c) {
		c.getSource().sendSuccess(() -> Component.literal(
				"/rimuru awaken, release, slime, wings, stomach. Keys: R uses a skill, V changes skill, K opens the skill tree."), false);
		return 1;
	}

	private static boolean requireAwake(ServerPlayer player) {
		if (PowerData.has(player, "awake")) return true;
		player.sendSystemMessage(Component.literal("Eat a Slime Core first."));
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
