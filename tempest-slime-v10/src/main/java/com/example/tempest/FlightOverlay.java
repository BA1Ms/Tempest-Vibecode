package com.example.tempest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Speed lines and impact frames drawn over the screen. */
final class FlightOverlay {
	private static long ticks;
	private static long updated = -100;
	private static long impact = -100;
	private static int speed;

	static void receive(FlightPayload payload) {
		speed = payload.speed();
		updated = ticks;
		// At most one flash a second
		if (payload.impact() && ticks - impact >= 20) impact = ticks;
	}

	static void tick() {
		ticks++;
	}

	static void draw(GuiGraphicsExtractor graphics) {
		int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		long age = ticks - impact;
		if (age >= 0 && age < 6) {
			if (age < 2) {
				graphics.fill(0, 0, width, height, 0xC0FFFFFF);
				rays(graphics, width, height, 40, 0.18, 0xFF000000);
			} else if (age < 4) {
				graphics.fill(0, 0, width, height, 0xC0000000);
				rays(graphics, width, height, 40, 0.22, 0xFFFFFFFF);
			} else {
				rays(graphics, width, height, 28, 0.35, 0x90AEE4FF);
			}
		} else if (speed > 30 && ticks - updated < 8) {
			rays(graphics, width, height, speed / 3, 0.62, 0x50FFFFFF);
		}
	}

	/** Lines pointing at the middle of the screen, starting a given fraction of the way out. */
	private static void rays(GuiGraphicsExtractor graphics, int width, int height, int count, double inner, int color) {
		double reach = Math.hypot(width, height) / 2;
		for (int i = 0; i < count; i++) {
			// A cheap scramble so the lines jitter every other tick
			double noise = ((i * 7919L + (ticks / 2) * 104729L) % 1000) / 1000.0;
			double angle = (i + noise) * Math.PI * 2 / count;
			int start = (int) (reach * (inner + noise * 0.15));
			graphics.pose().pushMatrix();
			graphics.pose().translate(width / 2.0F, height / 2.0F);
			graphics.pose().rotate((float) angle);
			graphics.fill(start, 0, (int) reach, noise > 0.5 ? 2 : 1, color);
			graphics.pose().popMatrix();
		}
	}
}
