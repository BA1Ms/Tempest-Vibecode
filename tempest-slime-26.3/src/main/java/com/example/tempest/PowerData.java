package com.example.tempest;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Per-player flags, saved with the world and kept after death. */
public final class PowerData {
	private static final AttachmentType<List<String>> FLAGS = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("tempestslime", "flags"),
			builder -> builder.persistent(Codec.STRING.listOf()).copyOnDeath());

	static void init() {
		// Loading this class registers the attachment
	}

	static boolean has(ServerPlayer player, String flag) {
		return player.getAttachedOrElse(FLAGS, List.of()).contains(flag);
	}

	static void set(ServerPlayer player, String flag, boolean on) {
		List<String> flags = new ArrayList<>(player.getAttachedOrElse(FLAGS, List.of()));
		flags.remove(flag);
		if (on) flags.add(flag);
		player.setAttached(FLAGS, List.copyOf(flags));
	}
}
