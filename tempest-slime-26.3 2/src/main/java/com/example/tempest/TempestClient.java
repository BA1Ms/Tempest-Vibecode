package com.example.tempest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class TempestClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("tempestslime", "skills"));
		KeyMapping cast = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.tempestslime.cast", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.tempestslime.next", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (cast.consumeClick()) send(false);
			while (next.consumeClick()) send(true);
		});
	}

	private static void send(boolean next) {
		if (ClientPlayNetworking.canSend(KeyPayload.TYPE)) ClientPlayNetworking.send(new KeyPayload(next));
	}
}
