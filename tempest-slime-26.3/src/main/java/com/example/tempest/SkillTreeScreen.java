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
	private static final int RADIUS = 17;
	private static final int LEARNED = 0xFFF2B93B;
	private static final int AVAILABLE = 0xFFFFFFFF;
	private static final int LOCKED = 0xFF50505C;
	// One color per branch, in the same order as AROUND
	private static final int[] BRANCH = {
			0xFFFFE066, 0xFF4FB8F0, 0xFF66E0C0, 0xFFB070F0, 0xFF8878FF,
			0xFFE8E8F0, 0xFF9090B0, 0xFFF07090, 0xFFFF9F45};
	// Neighbors in this list are related, so branches do not cross
	private static final Skill[] AROUND = {
			Skill.MEGIDDO, Skill.WATER_BLADE, Skill.GREAT_SAGE, Skill.BLACK_FLAME, Skill.BLACK_LIGHTNING,
			Skill.STICKY_STEEL_THREAD, Skill.SHADOW_MOTION, Skill.PREDATOR, Skill.BEELZEBUTH};

	private record Node(Skill skill, int tier, float x, float y) {}

	private final List<Node> nodes = new ArrayList<>();
	private double panX;
	private double panY;
	private double zoom = 0.75;
	private boolean placed;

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
				double distance = 64 + (depth - 1 + tier) * 50;
				nodes.add(new Node(skill, tier,
						(float) (Math.cos(angle) * distance), (float) (Math.sin(angle) * distance)));
			}
		}
		if (!placed) {
			zoom = Math.max(0.5, Math.min(1.0, Math.min(this.width, this.height) / 420.0));
			placed = true;
		}
		this.addRenderableWidget(Button.builder(Component.literal("Center"), b -> {
					panX = 0;
					panY = 0;
				})
				.bounds(6, this.height - 24, 54, 20)
				.build());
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

	private static int branch(Skill skill) {
		for (int i = 0; i < AROUND.length; i++) {
			if (AROUND[i] == skill) return BRANCH[i];
		}
		return AVAILABLE;
	}

	/** Learned nodes take the branch color, buyable ones are white, the rest are grey. */
	private static int color(Node node) {
		if (owns(node.skill(), node.tier())) return branch(node.skill());
		return available(node) ? AVAILABLE : LOCKED;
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
			TempestClient.send(Keys.UNLOCK + node.skill().ordinal() * 7 + node.tier());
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
		zoom = Math.max(0.25, Math.min(2.0, zoom * Math.pow(1.15, vertical)));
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
				case CAPACITY -> Items.GLASS_BOTTLE;
				case FLOW -> Items.FEATHER;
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
		graphics.fill(0, 0, this.width, this.height, 0xF20B0B14);
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) (this.width / 2.0 + panX), (float) (this.height / 2.0 + panY));
		graphics.pose().scale((float) zoom, (float) zoom);

		// Faint nine-sided rings, one for each step outward
		for (int ring = 0; ring < 9; ring++) {
			float radius = 64 + ring * 50;
			for (int i = 0; i < AROUND.length; i++) {
				double a = Math.toRadians(-90 + i * 360.0 / AROUND.length);
				double c = Math.toRadians(-90 + (i + 1) * 360.0 / AROUND.length);
				line(graphics, (float) (Math.cos(a) * radius), (float) (Math.sin(a) * radius),
						(float) (Math.cos(c) * radius), (float) (Math.sin(c) * radius), 0xFF1C1C2C);
			}
		}
		for (Node node : nodes) {
			Node from = null;
			if (node.tier() > 0) from = find(node.skill(), node.tier() - 1);
			else if (node.skill().parent() != null) from = find(node.skill().parent(), 0);
			line(graphics, from == null ? 0 : from.x(), from == null ? 0 : from.y(), node.x(), node.y(), color(node));
		}
		hexagon(graphics, 0, 0, RADIUS + 7, AVAILABLE);
		hexagon(graphics, 0, 0, RADIUS + 4, 0xFF202030);
		graphics.item(new ItemStack(ModItems.SLIME_CORE), -8, -8);
		for (Node node : nodes) {
			int x = Math.round(node.x());
			int y = Math.round(node.y());
			int radius = node.tier() == 0 ? RADIUS + 3 : RADIUS - 2;
			boolean learned = owns(node.skill(), node.tier());
			hexagon(graphics, x, y, radius, color(node));
			hexagon(graphics, x, y, radius - 3, learned ? 0xFF34344C : 0xFF14141E);
			graphics.item(new ItemStack(icon(node)), x - 8, y - 8);
		}
		// Names go last so lines and nodes never cover them
		for (Node node : nodes) {
			if (node.tier() != 0) continue;
			int x = Math.round(node.x());
			int y = Math.round(node.y()) + RADIUS + 6;
			int half = this.font.width(node.skill().title) / 2 + 2;
			graphics.fill(x - half, y - 2, x + half, y + 10, 0xE0000000);
			graphics.centeredText(this.font, node.skill().title, x, y, branch(node.skill()));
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
