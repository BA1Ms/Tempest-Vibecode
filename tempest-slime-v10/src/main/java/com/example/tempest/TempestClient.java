package com.example.tempest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class TempestClient implements ClientModInitializer {
	/** Latest values from the server. */
	static SyncPayload state;
	private static boolean holding;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("tempestslime", "skills"));
		KeyMapping cast = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.tempestslime.cast", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.tempestslime.next", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));

		KeyMapping tree = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.tempestslime.tree", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));

		ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, context) -> state = payload);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("tempestslime", "magicules"),
				(graphics, deltaTracker) -> drawBar(graphics));

		ClientPlayNetworking.registerGlobalReceiver(FlightPayload.TYPE,
				(payload, context) -> FlightOverlay.receive(payload));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("tempestslime", "flight"),
				(graphics, deltaTracker) -> FlightOverlay.draw(graphics));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			FlightOverlay.tick();
			while (cast.consumeClick()) {
				send(Keys.CAST);
				holding = true;
			}
			if (holding && !cast.isDown()) {
				send(Keys.STOP);
				holding = false;
			}
			while (next.consumeClick()) send(Keys.NEXT);
			while (tree.consumeClick()) {
				if (state != null && state.awake()) {
					send(Keys.SYNC);
					client.gui.setScreen(new SkillTreeScreen());
				}
			}
		});
	}

	static void send(int action) {
		if (ClientPlayNetworking.canSend(KeyPayload.TYPE)) ClientPlayNetworking.send(new KeyPayload(action));
	}

	private static void drawBar(GuiGraphicsExtractor graphics) {
		SyncPayload now = state;
		if (now == null || !now.awake()) return;
		Font font = Minecraft.getInstance().font;
		graphics.fill(5, 28, 22, 45, 0xE5091729);
		Sigils.draw(graphics, Skill.values()[now.selected()].name(), 14, 36, 0xFF72EAFF);
		int width = 100;
		int filled = width * now.magicules() / Math.max(1, now.max());
		graphics.text(font, "Magicules " + now.magicules() + "/" + now.max(), 8, 8, 0xFFFFFFFF, true);
		graphics.fill(7, 19, 9 + width, 27, 0xFF101828);
		graphics.fill(8, 20, 8 + filled, 26, 0xFF4FB8F0);
		graphics.text(font, Skill.values()[now.selected()].title + (Skill.values()[now.selected()].held ? " (hold)" : ""), 26, 32, 0xFFAEE4FF, true);
	}
}
