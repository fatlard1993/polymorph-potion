package justfatlard.polymorph_potion;

import java.util.List;
import justfatlard.pandorical.api.EntityRendererRegistry;
import justfatlard.pandorical.api.ItemRegistration;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Main implements ModInitializer {
	public static final String MOD_ID = "polymorph-potion-justfatlard";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** How long each strength lasts. */
	static final int[] TICKS = {60 * 20, 120 * 20, 240 * 20};
	private static final String[] LEVELS = {"", " II", " III"}, SUFFIXES = {"", "_2", "_3"};

	public static final List<PolymorphPotionItem> POTIONS = List.of(potion(0), potion(1), potion(2));
	public static final List<PolymorphDrinkItem> DRINKS = List.of(drink(0), drink(1), drink(2));

	public static final EntityType<ThrownPolymorph> THROWN = EntityType.Builder.<ThrownPolymorph>of(ThrownPolymorph::new, MobCategory.MISC)
		.sized(0.25F, 0.25F)
		.clientTrackingRange(4)
		.updateInterval(10)
		.build(ResourceKey.create(Registries.ENTITY_TYPE, id("polymorph_potion")));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	static MutableComponent say(String key, String fallback, Object... with) {
		return Component.translatableWithFallback("message." + MOD_ID + "." + key, fallback, with);
	}

	private static PolymorphPotionItem potion(int level) {
		return new PolymorphPotionItem(properties("polymorph_potion" + SUFFIXES[level]), TICKS[level]);
	}

	private static PolymorphDrinkItem drink(int level) {
		return new PolymorphDrinkItem(properties("polymorph_drink" + SUFFIXES[level]).usingConvertsTo(Items.GLASS_BOTTLE), TICKS[level], LEVELS[level]);
	}

	private static Item.Properties properties(String name) {
		return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name))).stacksTo(1);
	}

	private static void register(String name, Item item) {
		Identifier id = id(name);
		PandoricalApi.content().registerItem(id.toString(), new ItemRegistration().model(MOD_ID + ":item/" + name).maxStackSize(1));
		Registry.register(BuiltInRegistries.ITEM, id, item);
	}

	static String clock(int ticks) {
		int seconds = Math.ceilDiv(ticks, 20);
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	@Override
	public void onInitialize() {
		for (int level = 0; level < TICKS.length; level++) {
			register("polymorph_potion" + SUFFIXES[level], POTIONS.get(level));
			register("polymorph_drink" + SUFFIXES[level], DRINKS.get(level));
		}
		PandoricalApi.content().registerModAssets(MOD_ID);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, id("polymorph_potion"), THROWN);
		PandoricalApi.registerEntityRenderer(THROWN, EntityRendererRegistry.KEY_THROWN_ITEM);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output -> {
			for (PolymorphPotionItem potion : POTIONS) output.accept(potion.labelled());
			for (PolymorphDrinkItem drink : DRINKS) output.accept(drink.of(EntityTypes.FOX));
		});

		Away.register();
		Controls.register();
		PolymorphDrinkItem.register();
		PolymorphDream.register();
		LOGGER.info("Polymorph Potion loaded");
	}
}
