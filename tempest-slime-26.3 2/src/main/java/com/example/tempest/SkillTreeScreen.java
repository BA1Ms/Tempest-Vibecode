package com.example.tempest;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Icon nodes joined by lines, growing from left to right. */
public class SkillTreeScreen extends Screen {
	private static final int NODE = 26;
	private static final int COLUMN = 56;
	private static final int LEARNED = 0xFFF2B93B;
	private static final int AVAILABLE = 0xFFFFFFFF;
	private static final int LOCKED = 0xFF555555;

	private SyncPayload shown;

	public SkillTreeScreen() {
		super(Component.literal("Skill Tree"));
	}

	@Override
	protected void init() {
		shown = TempestClient.state;
		for (Skill skill : Skill.values()) {
			String status = owns(skill) ? "Learned" : "Cost: " + skill.points + " skill points";
			Button button = Button.builder(Component.literal(""),
							b -> TempestClient.send(Keys.UNLOCK + skill.ordinal()))
					.bounds(nodeX(skill.column), nodeY(skill.height), NODE, NODE)
					.tooltip(Tooltip.create(Component.literal(skill.title + "\n" + skill.description
							+ "\nUses " + skill.magicules + " magicules\n" + status)))
					.build();
			button.active = available(skill);
			this.addRenderableWidget(button);
		}
		this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
				.bounds(this.width / 2 - 50, this.height - 24, 100, 20)
				.build());
	}

	private int nodeX(int column) {
		return this.width / 2 - (3 * COLUMN + NODE) / 2 + column * COLUMN;
	}

	private int nodeY(int height) {
		return this.height / 2 - NODE / 2 + height;
	}

	private boolean owns(Skill skill) {
		return (shown.unlocked() & (1 << skill.ordinal())) != 0;
	}

	private boolean available(Skill skill) {
		return !owns(skill) && shown.points() >= skill.points
				&& (skill.parent() == null || owns(skill.parent()));
	}

	private int color(Skill skill) {
		return owns(skill) ? LEARNED : available(skill) ? AVAILABLE : LOCKED;
	}

	/** An elbow connector: across, then up or down, then across. */
	private void connect(GuiGraphicsExtractor graphics, int fromColumn, int fromHeight, Skill to) {
		int x1 = nodeX(fromColumn) + NODE;
		int y1 = nodeY(fromHeight) + NODE / 2;
		int x2 = nodeX(to.column);
		int y2 = nodeY(to.height) + NODE / 2;
		int middle = (x1 + x2) / 2;
		int color = color(to);
		graphics.fill(x1, y1 - 1, middle + 1, y1 + 1, color);
		graphics.fill(middle - 1, Math.min(y1, y2) - 1, middle + 1, Math.max(y1, y2) + 1, color);
		graphics.fill(middle, y2 - 1, x2, y2 + 1, color);
	}

	private void node(GuiGraphicsExtractor graphics, int x, int y, int frame, Item icon) {
		graphics.fill(x, y, x + NODE, y + NODE, frame);
		graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, 0xFF202030);
		graphics.item(new ItemStack(icon), x + 5, y + 5);
	}

	private static Item icon(Skill skill) {
		return switch (skill) {
			case PREDATOR -> Items.HOPPER;
			case GREAT_SAGE -> Items.BOOK;
			case WATER_BLADE -> Items.PRISMARINE_SHARD;
			case BLACK_FLAME -> Items.BLAZE_POWDER;
			case BLACK_LIGHTNING -> Items.NETHER_STAR;
			case STICKY_STEEL_THREAD -> Items.STRING;
			case SHADOW_MOTION -> Items.ENDER_PEARL;
			case BEELZEBUTH -> Items.ENDER_CHEST;
			case MEGIDDO -> Items.GLOWSTONE_DUST;
		};
	}

	@Override
	public void tick() {
		SyncPayload now = TempestClient.state;
		if (now.points() != shown.points() || now.unlocked() != shown.unlocked()) this.rebuildWidgets();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(nodeX(0) - 10, nodeY(-60) - 10, nodeX(3) + NODE + 10, nodeY(60) + NODE + 10, 0xC0101018);
		for (Skill skill : Skill.values()) {
			Skill parent = skill.parent();
			if (parent == null) connect(graphics, 0, 0, skill);
			else connect(graphics, parent.column, parent.height, skill);
		}
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		node(graphics, nodeX(0), nodeY(0), LEARNED, ModItems.SLIME_CORE);
		for (Skill skill : Skill.values()) {
			node(graphics, nodeX(skill.column), nodeY(skill.height), color(skill), icon(skill));
		}
		graphics.centeredText(this.font, "Skill Tree", this.width / 2, 8, AVAILABLE);
		graphics.centeredText(this.font, "Skill points: " + shown.points(), this.width / 2, 20, 0xFFAEE4FF);
	}

	@Override
	public boolean isPauseScreen() {
		// The server must keep running so unlocks take effect
		return false;
	}
}
