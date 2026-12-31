package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What being a mob is like while it lasts: the view, the going, the blows, and what everybody else sees. */
public class Being {
	@GameTest
	public void theModIsLoaded(GameTestHelper helper) {
		ServerSmoke.run(helper, Main.MOD_ID);
	}

	@GameTest(maxTicks = 1600)
	public void aCowWalksWhereItIsTold(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("WalkingCow", 0, -8), other = stage.player("Bystander", 6, -8);
		Mob cow = stage.mob(EntityTypes.COW, 3, 0, -8);
		player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 5));
		stage.level.addFreshEntity(new ItemEntity(stage.level, cow.getX(), cow.getY(), cow.getZ() + 2, new ItemStack(Items.EMERALD)));
		stage.be(player, cow);
		Vec3 from = cow.position();
		stage.after(1, () -> Stage.press(player, Stage.AHEAD));
		stage.after(61, () -> {
			Vec3 gone = cow.position().subtract(from);
			stage.check(gone.z > 4, "told to go ahead for three seconds, it went " + gone);
			stage.check(Math.abs(gone.x) < 1, "it wandered off to the side: " + gone);
			stage.check(player.getEyePosition().distanceTo(cow.getEyePosition()) < 0.35, "the view is from " + player.getEyePosition() + ", its eyes are at " + cow.getEyePosition());
			stage.check(!cow.broadcastToPlayer(player), "its controller is sent the mob their eyes are inside of");
			stage.check(cow.broadcastToPlayer(other), "somebody else is not sent the mob");
			stage.check(!player.broadcastToPlayer(other), "somebody else sees the player riding along");
			cow.setHealth(4F);
			stage.check(Controls.hearts(player, 20F) == 4F && player.getHealth() == 20F, "a cow with 4 health shows " + Controls.hearts(player, 20F) + ", on a player with " + player.getHealth());
			stage.check(player.getInventory().getItem(3).getCount() == 5, "being a cow cost them what they carry");
			stage.check(player.getInventory().countItem(Items.EMERALD) == 0, "a cow's controller picked up what it walked over");
			Body body = Controls.of(player).body;
			stage.check(body.distanceToSqr(stage.middle.getX() + 0.5, stage.middle.getY(), stage.middle.getZ() - 7.5) < 0.1, "the body did not stay: " + body.position());
			stage.done(player, other);
		});
	}

	/** Other mods ask the player where they stand, as Poopsmith does to leave a pile there. */
	@GameTest(maxTicks = 1600)
	public void itsPlayerStandsInTheBlockItStandsIn(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		List<EntityType<? extends Mob>> types = List.of(EntityTypes.COW, EntityTypes.CHICKEN, EntityTypes.SHEEP, EntityTypes.PIG, EntityTypes.FOX, EntityTypes.HORSE,
			EntityTypes.CREEPER, EntityTypes.ENDERMAN, EntityTypes.SILVERFISH, EntityTypes.IRON_GOLEM);
		Map<ServerPlayer, Mob> each = new LinkedHashMap<>();
		for (int i = 0; i < types.size(); i++) {
			ServerPlayer player = stage.player("Stands" + i, i * 2.6 - 12, -12);
			Mob mob = stage.mob(types.get(i), i * 2.6 - 12, 0, 0);
			each.put(player, mob);
			stage.be(player, mob);
		}
		stage.after(10, () -> {
			List<String> wrong = new ArrayList<>();
			each.forEach((player, mob) -> {
				if (!player.blockPosition().equals(mob.blockPosition())) wrong.add(mob.getType() + " at " + mob.position() + ", its player at " + player.position());
			});
			stage.check(wrong.isEmpty(), "not in the same block: " + wrong);
			stage.done(each.keySet().toArray(ServerPlayer[]::new));
		});
	}

	/** One of each way of going: walkers, hoppers, a cube, fliers, and the swimmers, whose own movement takes no telling. */
	@GameTest(maxTicks = 1660)
	public void everyKindGoesItsOwnWay(GameTestHelper helper) {
		Map<Mob, Double> ways = new LinkedHashMap<>();
		List<ServerPlayer> players = new ArrayList<>();
		Stage land = new Stage(helper), air = new Stage(helper), sea = new Stage(helper, land, air);
		sea.fill(-14, 0, -14, 14, 5, 14, Blocks.GLASS);
		sea.fill(-13, 0, -13, 13, 5, 13, Blocks.WATER);
		put(land, ways, players, 0, EntityTypes.ZOMBIE, EntityTypes.RABBIT, EntityTypes.SLIME, EntityTypes.CHICKEN, EntityTypes.SPIDER,
			EntityTypes.VILLAGER, EntityTypes.PIGLIN, EntityTypes.GOAT);
		put(air, ways, players, 6, EntityTypes.BEE, EntityTypes.PARROT, EntityTypes.GHAST, EntityTypes.BAT, EntityTypes.PHANTOM, EntityTypes.ALLAY,
			EntityTypes.VEX);
		put(sea, ways, players, 2, EntityTypes.COD, EntityTypes.DOLPHIN, EntityTypes.SQUID, EntityTypes.TURTLE, EntityTypes.GUARDIAN, EntityTypes.AXOLOTL);
		sea.after(1, () -> players.forEach(player -> {
			Mob mob = Controls.of(player).mob;
			double back = player.getScale() * player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE);
			sea.check(back > 2 + Math.max(mob.getBbWidth(), mob.getBbHeight()), "from outside, " + mob + " is seen from " + back + " blocks");
			Stage.press(player, Stage.AHEAD);
		}));
		sea.after(101, () -> {
			List<String> wrong = new ArrayList<>();
			ways.forEach((mob, from) -> {
				double gone = mob.getZ() - from;
				if (mob.isRemoved()) wrong.add(mob.getType() + " is gone");
				else if (Controls.of(mob) == null) wrong.add(mob.getType() + " is nobody's any more");
				else if (gone < 3) wrong.add(mob.getType() + " went " + gone);
			});
			land.check(wrong.isEmpty(), "told to go ahead for five seconds: " + wrong);
			for (Stage stage : List.of(land, air)) stage.level.getEntitiesOfClass(Mob.class, new AABB(stage.middle).inflate(30)).forEach(Mob::discard);
			sea.done(players.toArray(ServerPlayer[]::new));
		});
	}

	/** Looking up as it goes takes up what flies or swims, and nothing else. */
	@GameTest(maxTicks = 1600)
	public void whatFliesGoesUpWithTheLook(GameTestHelper helper) {
		Stage air = new Stage(helper), sea = new Stage(helper, air);
		sea.fill(-14, 0, -14, 14, 14, 14, Blocks.GLASS);
		sea.fill(-13, 0, -13, 13, 14, 13, Blocks.WATER);
		Map<Mob, Double> ways = new LinkedHashMap<>();
		List<ServerPlayer> players = new ArrayList<>();
		put(air, ways, players, 4, EntityTypes.GHAST, EntityTypes.PHANTOM, EntityTypes.BAT, EntityTypes.PARROT, EntityTypes.VEX);
		put(sea, ways, players, 1, EntityTypes.SQUID, EntityTypes.COD, EntityTypes.DOLPHIN);
		for (ServerPlayer player : players) player.forceSetRotation(0F, false, -50F, false);
		sea.after(1, () -> players.forEach(player -> Stage.press(player, Stage.AHEAD)));
		sea.after(61, () -> {
			List<String> wrong = new ArrayList<>();
			for (Mob mob : ways.keySet()) {
				double floor = mob.level() == air.level && mob.blockPosition().distSqr(air.middle) < mob.blockPosition().distSqr(sea.middle) ? 4 : 1;
				double up = mob.getY() - air.middle.getY() - floor;
				if (up < 1.5) wrong.add(mob.getType() + " went up " + up);
			}
			air.check(wrong.isEmpty(), "looking up for three seconds: " + wrong);
			air.level.getEntitiesOfClass(Mob.class, new AABB(air.middle).inflate(30)).forEach(Mob::discard);
			sea.done(players.toArray(ServerPlayer[]::new));
		});
	}

	private static void put(Stage stage, Map<Mob, Double> ways, List<ServerPlayer> players, double up, EntityType<?>... types) {
		for (int i = 0; i < types.length; i++) {
			@SuppressWarnings("unchecked")
			Mob mob = stage.mob((EntityType<Mob>) types[i], i * 3.2 - 11, up, -11);
			if (mob instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin) piglin.setImmuneToZombification(true);
			mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
			ServerPlayer player = stage.player("Goes" + players.size(), i * 3.2 - 11, -13);
			player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400));
			stage.be(player, mob);
			ways.put(mob, mob.getZ());
			players.add(player);
		}
	}

	@GameTest(maxTicks = 1560)
	public void aLeftClickIsItsOwnBlow(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Striker", 0, -4);
		Mob zombie = stage.mob(EntityTypes.ZOMBIE, 0, 0, 0), pig = stage.mob(EntityTypes.PIG, 0, 0, 1.4);
		pig.setNoAi(true);
		stage.be(player, zombie);
		player.forceSetRotation(0F, false, 40F, false);
		stage.after(3, () -> {
			stage.check(Controls.took(player, Controls.Click.LEFT), "the click was the player's own");
			stage.check(pig.getHealth() < pig.getMaxHealth(), "a zombie's blow at the pig in front of it did nothing");
			stage.check(pig.getLastHurtByMob() == zombie, "the pig was hurt by " + pig.getLastHurtByMob());
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1560)
	public void aSkeletonShootsWhereItsControllerLooks(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Archer", 0, -8);
		Mob skeleton = stage.mob(EntityTypes.SKELETON, 0, 0, -6), cow = stage.mob(EntityTypes.COW, 0, 0, 2);
		skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		skeleton.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		cow.setNoAi(true);
		stage.fill(-1, 0, 4, 1, 3, 4, Blocks.STONE);
		stage.be(player, skeleton);
		player.forceSetRotation(0F, false, 5F, false);
		stage.after(3, () -> Controls.took(player, Controls.Click.LEFT));
		stage.after(4, () -> stage.check(!stage.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class,
			new AABB(stage.middle).inflate(14), arrow -> arrow.getOwner() == skeleton).isEmpty(), "no arrow of the skeleton's is in the air"));
		stage.after(40, () -> stage.done(player));
	}

	/** Its goals run for a right click, at whatever is looked at, and only then. */
	@GameTest(maxTicks = 1700)
	public void aBlazesOwnMoveIsItsFire(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Blazer", 0, -10);
		Mob blaze = stage.mob(EntityTypes.BLAZE, 0, 0, -8);
		stage.be(player, blaze);
		boolean[] fired = new boolean[1];
		AABB round = new AABB(stage.middle).inflate(30);
		helper.onEachTick(() -> fired[0] |= !stage.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball.class, round).isEmpty());
		stage.after(40, () -> {
			stage.check(!fired[0], "it fired by itself");
			Controls.took(player, Controls.Click.RIGHT);
		});
		stage.after(140, () -> {
			stage.check(fired[0], "a right click brought no fireball, from " + blaze.position() + ", acting " + Controls.of(player).acting + " at " + Controls.of(player).target);
			stage.check(blaze.getTarget() == null, "it is still after what it was pointed at");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1640)
	public void aChickenLaysAnEggButNotOneAClick(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Hen", 0, -8);
		Mob chicken = stage.mob(EntityTypes.CHICKEN, 0, 0, 0);
		stage.be(player, chicken);
		stage.after(2, () -> Controls.took(player, Controls.Click.RIGHT));
		stage.after(60, () -> {
			stage.check(eggs(stage) == 1, "a right click brought " + eggs(stage) + " eggs");
			Controls.took(player, Controls.Click.RIGHT);
		});
		stage.after(80, () -> {
			stage.check(eggs(stage) == 1, "another straight after makes " + eggs(stage) + " eggs");
			stage.done(player);
		});
	}

	private static int eggs(Stage stage) {
		return stage.level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.middle).inflate(14), item -> item.getItem().is(Items.EGG)
			|| item.getItem().is(Items.BROWN_EGG) || item.getItem().is(Items.BLUE_EGG)).stream().mapToInt(item -> item.getItem().getCount()).sum();
	}

	@GameTest(maxTicks = 1640)
	public void aSheepEatsTheGrassAndHasItsWoolBack(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Grazer", 0, -8);
		Sheep sheep = stage.mob(EntityTypes.SHEEP, 0, 0, 0);
		sheep.setNoAi(true);
		sheep.setSheared(true);
		stage.after(1, () -> {
			sheep.setNoAi(false);
			stage.fill(-2, -1, -2, 2, -1, 2, Blocks.GRASS_BLOCK);
			stage.be(player, sheep);
			Controls.took(player, Controls.Click.RIGHT);
		});
		stage.after(60, () -> {
			stage.check(!sheep.isSheared(), "it has no wool yet");
			stage.check(stage.level.getBlockState(sheep.blockPosition().below()).is(Blocks.DIRT), "the grass is not eaten");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1640)
	public void aFoxPouncesOnWhatItLooksAt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Pouncer", 0, -10);
		Fox fox = stage.mob(EntityTypes.FOX, 0, 0, -5);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, 0);
		cow.setNoAi(true);
		stage.be(player, fox);
		double[] rose = new double[1];
		helper.onEachTick(() -> rose[0] = Math.max(rose[0], fox.getY() - stage.middle.getY()));
		stage.after(5, () -> Controls.took(player, Controls.Click.RIGHT));
		stage.after(10, () -> stage.check(fox.isPouncing(), "it is not pouncing"));
		stage.after(50, () -> {
			stage.check(rose[0] > 2, "it rose only " + rose[0]);
			stage.check(cow.getHealth() < cow.getMaxHealth(), "it came down at " + fox.position() + " and did not bite the cow at " + cow.position());
			stage.check(!fox.isPouncing(), "it is pouncing still");
			fox.snapTo(stage.middle.getX() - 5, stage.middle.getY(), stage.middle.getZ());
		});
		stage.after(60, () -> Controls.took(player, Controls.Click.RIGHT));
		stage.after(65, () -> {
			stage.check(fox.isPouncing(), "it does not pounce again");
			Controls.end(Controls.of(player), Controls.Ending.STOPPED);
			stage.check(!fox.isPouncing(), "left halfway through a pounce, it is pouncing for good");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1640)
	public void aGoatRamsWhatIsInItsWay(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Rammer", 0, -12), other = stage.player("Butter", 8, -12);
		Goat goat = stage.mob(EntityTypes.GOAT, 0, 0, -8), butting = stage.mob(EntityTypes.GOAT, 8, 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, -2);
		cow.setNoAi(true);
		stage.fill(6, 0, -1, 10, 2, -1, Blocks.STONE);
		stage.be(player, goat);
		stage.be(other, butting);
		double from = cow.getZ();
		stage.after(5, () -> {
			Controls.took(player, Controls.Click.RIGHT);
			Controls.took(other, Controls.Click.RIGHT);
		});
		stage.after(20, () -> {
			stage.check(cow.getHealth() == cow.getMaxHealth(), "it rammed without lowering its head first");
			cow.setNoAi(false);
		});
		stage.after(60, () -> {
			stage.check(cow.getHealth() < cow.getMaxHealth(), "it is at " + goat.position() + " and has not hit the cow at " + cow.position());
			stage.check(cow.getZ() - from > 2, "the cow was knocked only " + (cow.getZ() - from));
			stage.check(!butting.hasLeftHorn() || !butting.hasRightHorn(), "a stone wall cost the other no horn, at " + butting.position());
			stage.done(player, other);
		});
	}

	@GameTest(maxTicks = 1620)
	public void aHorseLeapsAhead(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Leaper", 0, -12);
		Mob horse = stage.mob(EntityTypes.HORSE, 0, 0, -8);
		stage.be(player, horse);
		double[] rose = new double[1];
		Vec3[] from = new Vec3[1];
		helper.onEachTick(() -> rose[0] = Math.max(rose[0], horse.getY() - stage.middle.getY()));
		stage.after(5, () -> {
			from[0] = horse.position();
			Controls.took(player, Controls.Click.RIGHT);
		});
		stage.after(45, () -> {
			stage.check(rose[0] > 1.5, "it rose only " + rose[0]);
			stage.check(horse.getZ() - from[0].z > 4, "it went only " + (horse.getZ() - from[0].z) + " ahead");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1620)
	public void aCreepersFuseIsReal(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Creeping", 0, -12);
		Creeper creeper = stage.mob(EntityTypes.CREEPER, 0, 0, 4);
		stage.be(player, creeper);
		float health = player.getHealth();
		BlockPos under = creeper.blockPosition().below();
		stage.level.setBlockAndUpdate(under, Blocks.DIRT.defaultBlockState());
		stage.after(2, () -> Controls.took(player, Controls.Click.RIGHT));
		stage.after(50, () -> {
			stage.check(creeper.isRemoved(), "it did not go off");
			stage.check(stage.level.getBlockState(under).isAir(), "it went off and broke nothing");
			stage.check(Controls.of(player) == null && !player.isPassenger(), "the player is still a creeper");
			stage.check(player.getHealth() == health, "it hurt the one who was it");
			stage.check(player.distanceToSqr(stage.middle.getX() + 0.5, stage.middle.getY(), stage.middle.getZ() - 11.5) < 1, "not back at their body: " + player.position());
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1540)
	public void anEndermanGoesWhereItsControllerLooks(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Ender", 0, -8);
		Mob enderman = stage.mob(EntityTypes.ENDERMAN, 0, 0, -6);
		stage.fill(-2, 0, 8, 2, 4, 8, Blocks.STONE);
		stage.be(player, enderman);
		player.forceSetRotation(0F, false, 5F, false);
		stage.after(3, () -> {
			Controls.took(player, Controls.Click.RIGHT);
			stage.check(enderman.getZ() > stage.middle.getZ() + 6, "it is at " + enderman.position() + " and not by the wall looked at");
			stage.done(player);
		});
	}

	/** From the thrown bottle to the mob, and brewed in a stand from an awkward potion and an eye of ender. */
	@GameTest(maxTicks = 2000)
	public void brewedAndThrown(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		BlockPos at = stage.middle;
		stage.level.setBlockAndUpdate(at, Blocks.BREWING_STAND.defaultBlockState());
		stage.level.setBlockAndUpdate(at.east(2), Blocks.BREWING_STAND.defaultBlockState());
		var stand = (net.minecraft.world.Container) stage.level.getBlockEntity(at);
		var second = (net.minecraft.world.Container) stage.level.getBlockEntity(at.east(2));
		ItemStack awkward = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.AWKWARD);
		for (var one : List.of(stand, second)) one.setItem(4, new ItemStack(Items.BLAZE_POWDER));
		stage.check(stand.canPlaceItem(3, new ItemStack(Items.ENDER_EYE)), "a stand takes no eye of ender");
		stage.check(second.canPlaceItem(0, new ItemStack(Main.POTIONS.getFirst())), "a stand takes no polymorph potion to strengthen");
		stand.setItem(0, awkward);
		stand.setItem(3, new ItemStack(Items.ENDER_EYE));
		second.setItem(0, new ItemStack(Main.POTIONS.getFirst()));
		second.setItem(3, new ItemStack(Items.GLOWSTONE_DUST));
		ServerPlayer player = stage.player("Brewer", 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, -4);
		// Left to wander while it brews, it shoves the thrower out of the splash.
		cow.setNoAi(true);
		stage.after(430, () -> {
			cow.setNoAi(false);
			stage.check(stand.getItem(0).is(Main.POTIONS.getFirst()), "an awkward potion and an eye of ender brewed " + stand.getItem(0));
			stage.check(second.getItem(0).is(Main.POTIONS.get(1)), "with glowstone it brewed " + second.getItem(0));
			cow.snapTo(stage.middle.getX() + 0.5, stage.middle.getY(), stage.middle.getZ() - 4.5);
			player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, second.getItem(0).copy());
			ThrownPolymorph thrown = new ThrownPolymorph(stage.level, player, player.getMainHandItem().copy());
			thrown.setPos(cow.getX(), cow.getY() + 0.7, cow.getZ() - 2);
			thrown.shoot(0, 0, 1, 1F, 0F);
			stage.level.addFreshEntity(thrown);
		});
		stage.after(445, () -> {
			Control control = Controls.of(player);
			stage.check(control != null && control.mob == cow, "nothing came of the potion: its bottle " + (stage.level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12)).isEmpty() ? "is spent" : "was given back")
				+ ", the thrower is " + player.distanceTo(cow) + " from the cow, " + cow.getHealth() + " health, refused now with " + Refusals.of(player, cow));
			stage.check(control.left > Main.TICKS[0] && control.left <= Main.TICKS[1], "the stronger potion lasts " + control.left + " ticks");
			stage.done(player);
		});
	}
}
