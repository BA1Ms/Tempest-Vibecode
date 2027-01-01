package com.example.tempest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A circular tree that grows outward from the Slime Core. Drag to move, scroll to zoom. */
public class SkillTreeScreen extends Screen {
	private static final int RADIUS = 12;
	private static final int LEARNED = 0xFFF2B93B;
	private static final int AVAILABLE = 0xFFFFFFFF;
	private static final int LOCKED = 0xFF555555;
	// Neighbors in this list are related, so branches do not cross
	private static final Skill[] AROUND = {
			Skill.MEGIDDO, Skill.WATER_BLADE, Skill.GREAT_SAGE, Skill.BLACK_FLAME, Skill.BLACK_LIGHTNING,
			Skill.STICKY_STEEL_THREAD, Skill.SHADOW_MOTION, Skill.PREDATOR, Skill.BEELZEBUTH};

	private record Node(Skill skill, int tier, float x, float y) {}

	private final List<Node> nodes = new ArrayList<>();
	private double panX;
	private double panY;
	private double zoom = 0.75;

	public SkillTreeScreen() {
		super(Component.literal("Skill Tree"));
	}

	@Override
	protected void init() {
		nodes.clear();
		for (int i = 0; i < AROUND.length; i++) {
			Skill skill = AROUND[i];
			double angle = Math.toRadians(-90 + i * 360.0 / AROUND.length);
			int depth = 1;
			for (Skill p = skill.parent(); p != null; p = p.parent()) depth++;
			for (int tier = 0; tier <= skill.upgrades().length; tier++) {
				double distance = 46 + (depth - 1 + tier) * 34;
				nodes.add(new Node(skill, tier,
						(float) (Math.cos(angle) * distance), (float) (Math.sin(angle) * distance)));
			}
		}
		this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
				.bounds(this.width - 60, this.height - 24, 54, 20)
				.build());
	}

	private Node find(Skill skill, int tier) {
		for (Node node : nodes) {
			if (node.skill() == skill && node.tier() == tier) return node;
		}
		return null;
	}

	private static boolean owns(Skill skill, int tier) {
		return (TempestClient.state.unlocked() & skill.bit(tier)) != 0;
	}

	private static boolean available(Node node) {
		Skill skill = node.skill();
		if (owns(skill, node.tier()) || TempestClient.state.points() < skill.cost(node.tier())) return false;
		if (node.tier() > 0) return owns(skill, node.tier() - 1);
		return skill.parent() == null || owns(skill.parent(), 0);
	}

	private static int color(Node node) {
		return owns(node.skill(), node.tier()) ? LEARNED : available(node) ? AVAILABLE : LOCKED;
	}

	/** The node under the mouse, or null. */
	private Node at(double mouseX, double mouseY) {
		double x = (mouseX - this.width / 2.0 - panX) / zoom;
		double y = (mouseY - this.height / 2.0 - panY) / zoom;
		for (Node node : nodes) {
			if (Math.hypot(x - node.x(), y - node.y()) <= RADIUS) return node;
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		Node node = at(event.x(), event.y());
		if (node != null && available(node)) {
			TempestClient.send(Keys.UNLOCK + node.skill().ordinal() * 5 + node.tier());
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		panX += dx;
		panY += dy;
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		zoom = Math.max(0.4, Math.min(2.0, zoom + vertical * 0.1));
		return true;
	}

	private static void line(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int color) {
		int steps = (int) Math.hypot(x2 - x1, y2 - y1);
		for (int i = 0; i <= steps; i++) {
			float t = steps == 0 ? 0 : (float) i / steps;
			int x = Math.round(x1 + (x2 - x1) * t);
			int y = Math.round(y1 + (y2 - y1) * t);
			graphics.fill(x - 1, y - 1, x + 1, y + 1, color);
		}
	}

	private static void hexagon(GuiGraphicsExtractor graphics, int x, int y, int radius, int color) {
		for (int row = -radius; row <= radius; row++) {
			int half = radius - Math.abs(row) / 2;
			graphics.fill(x - half, y + row, x + half, y + row + 1, color);
		}
	}

	private static Item icon(Node node) {
		if (node.tier() > 0) {
			return switch (node.skill().upgrades()[node.tier() - 1]) {
				case DAMAGE -> Items.IRON_SWORD;
				case RANGE -> Items.ARROW;
				case MASTERY -> Items.EXPERIENCE_BOTTLE;
			};
		}
		return switch (node.skill()) {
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
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(0, 0, this.width, this.height, 0xD0101018);
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) (this.width / 2.0 + panX), (float) (this.height / 2.0 + panY));
		graphics.pose().scale((float) zoom, (float) zoom);

		for (Node node : nodes) {
			Node from = null;
			if (node.tier() > 0) from = find(node.skill(), node.tier() - 1);
			else if (node.skill().parent() != null) from = find(node.skill().parent(), 0);
			line(graphics, from == null ? 0 : from.x(), from == null ? 0 : from.y(), node.x(), node.y(), color(node));
		}
		hexagon(graphics, 0, 0, RADIUS + 4, LEARNED);
		hexagon(graphics, 0, 0, RADIUS + 1, 0xFF202030);
		graphics.item(new ItemStack(ModItems.SLIME_CORE), -8, -8);
		for (Node node : nodes) {
			int x = Math.round(node.x());
			int y = Math.round(node.y());
			hexagon(graphics, x, y, RADIUS, color(node));
			hexagon(graphics, x, y, RADIUS - 2, 0xFF202030);
			graphics.item(new ItemStack(icon(node)), x - 8, y - 8);
		}
		graphics.pose().popMatrix();

		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(this.font, "Skill points: " + TempestClient.state.points()
				+ "  (drag to move, scroll to zoom)", this.width / 2, 8, AVAILABLE);

		Node hovered = at(mouseX, mouseY);
		if (hovered != null) {
			Skill skill = hovered.skill();
			String text = skill.title;
			if (hovered.tier() == 0) {
				text += "\n" + skill.description + "\nUses " + skill.magicules + " magicules";
			} else {
				Upgrade upgrade = skill.upgrades()[hovered.tier() - 1];
				text += ": " + upgrade.title + "\n" + upgrade.description;
			}
			text += owns(skill, hovered.tier()) ? "\nLearned" : "\nCost: " + skill.cost(hovered.tier()) + " skill points";
			graphics.setTooltipForNextFrame(this.font, this.font.split(Component.literal(text), 180), mouseX, mouseY);
		}
	}

	@Override
	public boolean isPauseScreen() {
		// The server must keep running so unlocks take effect
		return false;
	}
}
