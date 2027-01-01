package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;

/** The potion drunk: brewed with an egg or a head, and what it makes of whoever drinks it. */
public class Drinking {
	private static ItemStack brew(GameTestHelper helper, ItemStack bottle, Item with) {
		BrewingInput input = new BrewingInput(bottle, new ItemStack(with));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.BREWING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest
	public void brewedWithAnEggOrAHead(GameTestHelper helper) {
		List<String> wrong = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (!(item instanceof SpawnEggItem)) continue;
			EntityType<?> kind = TypedEntityData.getType(new ItemStack(item));
			ItemStack made = brew(helper, new ItemStack(Main.POTIONS.getFirst()), item);
			boolean refused = kind.builtInRegistryHolder().is(Refusals.REFUSED);
			if (refused ? !made.isEmpty() : !made.is(Main.DRINKS.getFirst()) || PolymorphDrinkItem.kindOf(made) != kind) wrong.add(item + " brews " + made);
		}
		helper.assertTrue(wrong.isEmpty(), wrong.toString());

		ItemStack creeper = brew(helper, new ItemStack(Main.POTIONS.get(1)), Items.CREEPER_HEAD);
		helper.assertTrue(creeper.is(Main.DRINKS.get(1)) && PolymorphDrinkItem.kindOf(creeper) == EntityTypes.CREEPER, "a creeper's head and a potion of the second strength brew " + creeper);
		helper.assertTrue(creeper.has(DataComponents.LORE) && creeper.has(DataComponents.CONSUMABLE), "it says nothing of itself, or cannot be drunk");
		ItemStack stronger = brew(helper, creeper, Items.GLOWSTONE_DUST);
		helper.assertTrue(stronger.is(Main.DRINKS.get(2)) && PolymorphDrinkItem.kindOf(stronger) == EntityTypes.CREEPER, "strengthened, it is " + stronger);
		for (Item not : List.of(Items.DRAGON_HEAD, Items.PLAYER_HEAD)) {
			ItemStack made = brew(helper, new ItemStack(Main.POTIONS.getFirst()), not);
			helper.assertTrue(made.isEmpty(), not + " brews " + made);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 1620)
	public void drunkToBeOne(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Drinker", 0, -4), cramped = stage.player("Cramped", 9, 9);
		Vec3 at = player.position();
		stage.fill(8, 2, 8, 10, 2, 10, net.minecraft.world.level.block.Blocks.STONE);
		cramped.setItemInHand(InteractionHand.MAIN_HAND, Main.DRINKS.getFirst().of(EntityTypes.IRON_GOLEM));
		stage.check(cramped.getMainHandItem().use(stage.level, cramped, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "drank to be a golem under a ceiling two blocks up");

		ItemStack drink = Main.DRINKS.get(1).of(EntityTypes.SHEEP);
		player.setItemInHand(InteractionHand.MAIN_HAND, drink);
		stage.check(drink.use(stage.level, player, InteractionHand.MAIN_HAND) != InteractionResult.FAIL && player.isUsingItem(), "would not drink it");
		player.stopUsingItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, drink.finishUsingItem(stage.level, player));
		stage.check(player.getMainHandItem().is(Items.GLASS_BOTTLE), "left holding " + player.getMainHandItem());
		stage.after(3, () -> {
			Control control = Controls.of(player);
			stage.check(control != null && control.mob.getType() == EntityTypes.SHEEP, "drank to be a sheep, and is " + (control == null ? "nobody" : control.mob));
			stage.check(control.left > Main.TICKS[0] && control.left <= Main.TICKS[1], "the second strength lasts " + control.left + " ticks");
			stage.check(control.mob.shouldBeSaved(), "a drink's sheep is not one that is saved");
			stage.check(control.body.isAlive() && control.body.position().distanceTo(at) < 1.5, "no body lies where they drank it");
			Stage.press(player, Stage.AHEAD);
		});
		Mob[] sheep = new Mob[1];
		stage.after(63, () -> {
			sheep[0] = Controls.of(player).mob;
			Vec3 left = sheep[0].position();
			stage.check(left.distanceTo(at) > 3, "the sheep went only to " + left);
			Controls.end(Controls.of(player), Controls.Ending.OVER);
			stage.check(sheep[0].isAlive() && sheep[0].position().distanceTo(left) < 0.1, "no sheep stands where they left off: " + sheep[0]);
			stage.check(!sheep[0].isPersistenceRequired(), "the sheep left behind is kept for good, which no ordinary one is");
			stage.check(player.position().distanceTo(at) < 1.5 && player.getHealth() == player.getMaxHealth(), "not back unhurt: " + player.position());
			player.setItemInHand(InteractionHand.MAIN_HAND, Main.DRINKS.getFirst().of(EntityTypes.VILLAGER));
			player.getMainHandItem().finishUsingItem(stage.level, player);
		});
		// Over where it began, with the villager standing on the body; and one that dies is dead, villager or not.
		stage.after(66, () -> {
			Mob villager = Controls.of(player).mob;
			Controls.end(Controls.of(player), Controls.Ending.STOPPED);
			stage.check(villager.isAlive() && player.position().distanceTo(at) < 2.5, "ended at once, they are at " + player.position() + ", and " + villager);
			villager.discard();
			player.setItemInHand(InteractionHand.MAIN_HAND, Main.DRINKS.getFirst().of(EntityTypes.VILLAGER));
			player.getMainHandItem().finishUsingItem(stage.level, player);
		});
		stage.after(69, () -> {
			Mob villager = Controls.of(player).mob;
			villager.hurtServer(stage.level, stage.level.damageSources().generic(), 1000F);
			stage.check(Controls.of(player) == null || !villager.isAlive(), "killed, and a villager still");
			stage.check(!villager.isAlive(), "the villager they drank to be did not die");
		});
		stage.after(72, () -> {
			stage.check(Controls.of(player) == null && player.getHealth() == player.getMaxHealth(), "not back unhurt from the dead villager");
			stage.done(player, cramped);
		});
	}
}
