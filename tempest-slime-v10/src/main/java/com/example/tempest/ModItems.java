package com.example.tempest;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumables;

public final class ModItems {
	private static final Identifier CORE_ID = Identifier.fromNamespaceAndPath("tempestslime", "slime_core");

	static final Item SLIME_CORE = Registry.register(BuiltInRegistries.ITEM, CORE_ID,
			new SlimeCoreItem(new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, CORE_ID))
					.stacksTo(16)
					.component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)));

	static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
				Identifier.fromNamespaceAndPath("tempestslime", "items"),
				FabricCreativeModeTab.builder()
						.title(Component.translatable("itemGroup.tempestslime.items"))
						.icon(() -> new ItemStack(SLIME_CORE))
						.displayItems((parameters, output) -> output.accept(SLIME_CORE))
						.build());
	}
}
