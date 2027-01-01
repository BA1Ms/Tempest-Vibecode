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
	private static final int[] PALETTE = {
			0xFFFFE066, 0xFF4FB8F0, 0xFF66E0C0, 0xFFB070F0, 0xFF8878FF, 0xFFF07090, 0xFFFF9F45};
	// Neighbors in this list are related, so branches do not cross
	private static final Skill[] AROUND = {
			Skill.MEGIDDO, Skill.WATER_JET, Skill.WATER_BLADE, Skill.BARRIER, Skill.GREAT_SAGE, Skill.BLACK_FLAME,
			Skill.PARALYSIS_BREATH, Skill.BLACK_LIGHTNING, Skill.VITALITY, Skill.MIGHT, Skill.SWIFTNESS, Skill.LEAP,
			Skill.TOUGHNESS, Skill.STICKY_STEEL_THREAD, Skill.MAGIC_FLIGHT, Skill.SHADOW_MOTION, Skill.PREDATOR,
			Skill.RECOVERY, Skill.BEELZEBUTH};

	private record Node(Skill skill, int tier, float x, float y) {}

	private final List<Node> nodes = new ArrayList<>();
	private double panX;
	private double panY;
	private double zoom = 0.75;
	private boolean placed;
	// Worked out once per server update instead of several times every frame
	private SyncPayload cached;
	private int[] colors = new int[0];
	private boolean[] learned = new boolean[0];

	public SkillTreeScreen() {
		super(Component.literal("Skill Tree"));
	}

	@Override
	protected void init() {
		nodes.clear();
		cached = null;
		for (int i = 0; i < AROUND.length; i++) {
			Skill skill = AROUND[i];
			double angle = Math.toRadians(-90 + i * 360.0 / AROUND.length);
			int depth = 1;
			for (Skill p = skill.parent(); p != null; p = p.parent()) depth++;
			for (int tier = 0; tier <= skill.upgrades().length; tier++) {
				double distance = 150 + (depth - 1 + tier) * 50;
				nodes.add(new Node(skill, tier,
						(float) (Math.cos(angle) * distance), (float) (Math.sin(angle) * distance)));
			}
		}
		if (!placed) {
			zoom = Math.max(0.5, Math.min(1.0, Math.min(this.width, this.height) / 600.0));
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
		return TempestClient.state.unlocked().contains("," + skill.name() + ":" + tier + ",");
	}

	private static boolean available(Node node) {
		Skill skill = node.skill();
		if (owns(skill, node.tier()) || TempestClient.state.points() < skill.cost(node.tier())) return false;
		if (node.tier() > 0) return owns(skill, node.tier() - 1);
		return skill.parent() == null || owns(skill.parent(), 0);
	}

	private static int branch(Skill skill) {
		for (int i = 0; i < AROUND.length; i++) {
			if (AROUND[i] == skill) return PALETTE[i % PALETTE.length];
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

	/** One rotated rectangle, however long the line is. */
	private static void line(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x1, y1);
		graphics.pose().rotate((float) Math.atan2(y2 - y1, x2 - x1));
		graphics.fill(0, -1, Math.round((float) Math.hypot(x2 - x1, y2 - y1)), 1, color);
		graphics.pose().popMatrix();
	}

	/** Five stacked strips that read as a hexagon. */
	private static void hexagon(GuiGraphicsExtractor graphics, int x, int y, int radius, int color) {
		int step = radius / 3;
		graphics.fill(x - radius, y - step, x + radius, y + step, color);
		graphics.fill(x - radius + step / 2 + 1, y - step * 2, x + radius - step / 2 - 1, y - step, color);
		graphics.fill(x - radius + step / 2 + 1, y + step, x + radius - step / 2 - 1, y + step * 2, color);
		graphics.fill(x - radius + step + 2, y - radius, x + radius - step - 2, y - step * 2, color);
		graphics.fill(x - radius + step + 2, y + step * 2, x + radius - step - 2, y + radius, color);
	}

	private void refresh() {
		if (cached == TempestClient.state) return;
		cached = TempestClient.state;
		colors = new int[nodes.size()];
		learned = new boolean[nodes.size()];
		for (int i = 0; i < nodes.size(); i++) {
			Node node = nodes.get(i);
			colors[i] = color(node);
			learned[i] = owns(node.skill(), node.tier());
		}
	}

	/** False for anything well outside the window, so it is not drawn. */
	private boolean visible(float x1, float y1, float x2, float y2) {
		double cx = this.width / 2.0 + panX;
		double cy = this.height / 2.0 + panY;
		double margin = 40 * zoom;
		return cx + Math.max(x1, x2) * zoom > -margin && cx + Math.min(x1, x2) * zoom < this.width + margin
				&& cy + Math.max(y1, y2) * zoom > -margin && cy + Math.min(y1, y2) * zoom < this.height + margin;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// Skips the blurred world, which would be hidden anyway
	}

	private static Item icon(Node node) {
		if (node.tier() > 0 && !node.skill().passive()) {
			return switch (node.skill().upgrades()[node.tier() - 1]) {
				case DAMAGE -> Items.IRON_SWORD;
				case RANGE -> Items.ARROW;
				case MASTERY -> Items.EXPERIENCE_BOTTLE;
				case CAPACITY -> Items.GLASS_BOTTLE;
				case FLOW -> Items.FEATHER;
				case LEVEL -> Items.EMERALD;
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
			case WATER_JET -> Items.WATER_BUCKET;
			case PARALYSIS_BREATH -> Items.FERMENTED_SPIDER_EYE;
			case BARRIER -> Items.SHIELD;
			case MAGIC_FLIGHT -> Items.PHANTOM_MEMBRANE;
			case RECOVERY -> Items.GLISTERING_MELON_SLICE;
			case VITALITY -> Items.GOLDEN_APPLE;
			case MIGHT -> Items.IRON_AXE;
			case SWIFTNESS -> Items.SUGAR;
			case LEAP -> Items.RABBIT_FOOT;
			case TOUGHNESS -> Items.IRON_CHESTPLATE;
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
			float radius = 150 + ring * 50;
			for (int i = 0; i < AROUND.length; i++) {
				double a = Math.toRadians(-90 + i * 360.0 / AROUND.length);
				double c = Math.toRadians(-90 + (i + 1) * 360.0 / AROUND.length);
				line(graphics, (float) (Math.cos(a) * radius), (float) (Math.sin(a) * radius),
						(float) (Math.cos(c) * radius), (float) (Math.sin(c) * radius), 0xFF1C1C2C);
			}
		}
		refresh();
		for (int i = 0; i < nodes.size(); i++) {
			Node node = nodes.get(i);
			Node from = null;
			if (node.tier() > 0) from = nodes.get(i - 1); // tiers are stored in order
			else if (node.skill().parent() != null) from = find(node.skill().parent(), 0);
			float x = from == null ? 0 : from.x();
			float y = from == null ? 0 : from.y();
			if (visible(x, y, node.x(), node.y())) line(graphics, x, y, node.x(), node.y(), colors[i]);
		}
		hexagon(graphics, 0, 0, RADIUS + 7, AVAILABLE);
		hexagon(graphics, 0, 0, RADIUS + 4, 0xFF202030);
		graphics.item(new ItemStack(ModItems.SLIME_CORE), -8, -8);
		for (int i = 0; i < nodes.size(); i++) {
			Node node = nodes.get(i);
			if (!visible(node.x(), node.y(), node.x(), node.y())) continue;
			int x = Math.round(node.x());
			int y = Math.round(node.y());
			int radius = node.tier() == 0 ? RADIUS + 3 : RADIUS - 2;
			hexagon(graphics, x, y, radius, colors[i]);
			hexagon(graphics, x, y, radius - 3, learned[i] ? 0xFF34344C : 0xFF14141E);
			// Icons are unreadable when zoomed far out, so leave off the upgrade ones
			if (node.tier() == 0 || zoom >= 0.45) graphics.item(new ItemStack(icon(node)), x - 8, y - 8);
		}
		// Names go last so lines and nodes never cover them
		for (Node node : nodes) {
			if (node.tier() != 0) continue;
			int x = Math.round(node.x());
			int y = Math.round(node.y()) + RADIUS + 6;
			if (!visible(node.x(), node.y(), node.x(), node.y())) continue;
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
				text += "\n" + skill.description;
				if (!skill.passive()) text += "\nUses " + skill.magicules + " magicules" + (skill.held ? " per second" : "");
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
