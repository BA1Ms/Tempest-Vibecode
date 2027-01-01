package com.example.tempest;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Two branches, each unlocked from the top down. */
public class SkillTreeScreen extends Screen {
	private static final int BUTTON_WIDTH = 150;
	private SyncPayload shown;

	public SkillTreeScreen() {
		super(Component.literal("Skill Tree"));
	}

	@Override
	protected void init() {
		shown = TempestClient.state;
		for (Skill skill : Skill.values()) {
			boolean owned = owns(skill);
			boolean available = !owned && shown.points() >= skill.points
					&& (skill.parent() == null || owns(skill.parent()));
			int x = this.width / 2 + (skill.branch == 0 ? -BUTTON_WIDTH - 5 : 5);
			int y = 45 + skill.row * 28;
			String label = skill.title + (owned ? " (learned)" : " [" + skill.points + " SP]");
			Button button = Button.builder(Component.literal(label),
							b -> TempestClient.send(Keys.UNLOCK + skill.ordinal()))
					.bounds(x, y, BUTTON_WIDTH, 20)
					.build();
			button.active = available;
			this.addRenderableWidget(button);
		}
		this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
				.bounds(this.width / 2 - 50, 45 + 5 * 28, 100, 20)
				.build());
	}

	private boolean owns(Skill skill) {
		return (shown.unlocked() & (1 << skill.ordinal())) != 0;
	}

	@Override
	public void tick() {
		SyncPayload now = TempestClient.state;
		// Rebuild only when something the buttons show has changed
		if (now.points() != shown.points() || now.unlocked() != shown.unlocked()) this.rebuildWidgets();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(this.font, "Skill Tree", this.width / 2, 12, 0xFFFFFFFF);
		graphics.centeredText(this.font, "Skill points: " + shown.points() + " (devour mobs to earn more)",
				this.width / 2, 26, 0xFFAEE4FF);
	}

	@Override
	public boolean isPauseScreen() {
		// The server must keep running so unlocks take effect
		return false;
	}
}
