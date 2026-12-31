package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a right click does for the kinds with a trick of their own. */
public class Doing {
	private static void click(ServerPlayer player) {
		Controls.took(player, Controls.Click.RIGHT);
	}

	private static void pool(Stage stage) {
		stage.fill(-8, 0, -8, 8, 5, 8, Blocks.GLASS);
		stage.fill(-7, 0, -7, 7, 5, 7, Blocks.WATER);
	}

	@GameTest(maxTicks = 1650)
	public void anArmadilloIsInItsShellUntilItGoes(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Shelled", 0, -12);
		Armadillo armadillo = stage.mob(EntityTypes.ARMADILLO, 0, 0, -8);
		stage.be(player, armadillo);
		stage.after(2, () -> click(player));
		stage.after(30, () -> {
			stage.check(armadillo.shouldHideInShell(), "it is not in its shell but " + armadillo.getState());
			float before = armadillo.getHealth();
			armadillo.hurtServer(stage.level, stage.level.damageSources().generic(), 5F);
			stage.check(before - armadillo.getHealth() < 3, "in its shell, a blow of 5 took " + (before - armadillo.getHealth()));
			Stage.press(player, Stage.AHEAD);
		});
		double[] from = new double[1];
		stage.after(45, () -> {
			stage.check(!armadillo.isScared(), "told to go, it is rolled up still");
			from[0] = armadillo.getZ();
		});
		stage.after(75, () -> {
			stage.check(armadillo.getZ() - from[0] > 1, "out of its shell it went " + (armadillo.getZ() - from[0]));
			Stage.press(player, Stage.STILL);
			// A blow has it roll up by itself, and nothing but its own thinking would unroll it.
			armadillo.rollUp();
		});
		stage.after(100, () -> {
			stage.check(armadillo.isScared(), "a blow's roll did not last");
			Stage.press(player, Stage.AHEAD);
		});
		stage.after(110, () -> {
			stage.check(!armadillo.isScared(), "rolled up by a blow, it cannot be had out again");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1700)
	public void anAxolotlPlaysDeadAndHeals(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		pool(stage);
		ServerPlayer player = stage.player("Dead", 0, -12);
		Axolotl axolotl = stage.mob(EntityTypes.AXOLOTL, 0, 2, 0);
		stage.be(player, axolotl);
		stage.after(2, () -> {
			axolotl.setHealth(4F);
			click(player);
		});
		stage.after(110, () -> {
			stage.check(axolotl.isPlayingDead(), "it does not play dead");
			stage.check(axolotl.getHealth() >= 6F, "after five seconds it has " + axolotl.getHealth());
			click(player);
			stage.check(!axolotl.isPlayingDead(), "another click does not end it");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aBatHangsUntilItGoes(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		stage.fill(-6, 5, -6, 6, 5, 6, Blocks.STONE);
		ServerPlayer player = stage.player("Hanger", 0, -12);
		Bat bat = stage.mob(EntityTypes.BAT, 0, 2, 0);
		stage.be(player, bat);
		stage.after(5, () -> click(player));
		double[] at = new double[1];
		stage.after(40, () -> {
			stage.check(bat.isResting(), "it does not hang");
			at[0] = bat.getZ();
			stage.check(bat.getY() > stage.middle.getY() + 3.5, "it hangs in the air, " + (bat.getY() - stage.middle.getY()) + " up under a ceiling at 5");
			Stage.press(player, Stage.AHEAD);
		});
		stage.after(60, () -> {
			stage.check(!bat.isResting() && bat.getZ() - at[0] > 1, "told to go, it went " + (bat.getZ() - at[0]));
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aBeeTakesNectarToTheCropsUnderIt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Bumble", 0, -12);
		Bee bee = stage.mob(EntityTypes.BEE, 0, 1.2, 0);
		stage.fill(-1, -1, -1, 1, -1, 1, Blocks.FARMLAND);
		stage.fill(-1, 0, -1, 1, 0, 1, Blocks.WHEAT);
		stage.be(player, bee);
		stage.after(2, () -> {
			click(player);
			stage.check(!bee.hasNectar() && ages(stage) == 0, "with no flower it has nectar, or the wheat grew " + ages(stage));
		});
		stage.after(50, () -> {
			stage.level.setBlock(stage.middle.offset(0, 0, 2), Blocks.DANDELION.defaultBlockState(), 2);
			bee.snapTo(Vec3.atBottomCenterOf(stage.middle).add(0, 1.2, 0));
			click(player);
			stage.check(bee.hasNectar(), "beside a flower it got no nectar");
			stage.check(ages(stage) == 0, "the wheat grew before it had any");
		});
		stage.after(100, () -> {
			bee.snapTo(Vec3.atBottomCenterOf(stage.middle).add(0, 1.2, 0));
			click(player);
			stage.check(ages(stage) == 9, "nine plants grew " + ages(stage) + " stages");
			stage.check(bee.hasNectar(), "nine crops spent a load for ten");
		});
		stage.after(150, () -> {
			bee.snapTo(Vec3.atBottomCenterOf(stage.middle).add(0, 1.2, 0));
			click(player);
			stage.check(ages(stage) == 10 && !bee.hasNectar(), "one load grew " + ages(stage) + " stages");
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aWitherShootsOnlyWhenTold(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Wither", 0, -12);
		WitherBoss wither = stage.mob(EntityTypes.WITHER, 0, 1, -7);
		Mob cow = stage.mob(EntityTypes.COW, 5, 0, -7);
		cow.setNoAi(true);
		wither.setAlternativeTarget(1, cow.getId());
		stage.be(player, wither);
		int[] skulls = new int[2];
		boolean[] told = new boolean[1];
		helper.onEachTick(() -> {
			for (WitherSkull skull : stage.level.getEntitiesOfClass(WitherSkull.class, new AABB(stage.middle).inflate(40))) {
				if (!told[0]) skulls[0]++;
				else if (skull.isDangerous()) skulls[1]++;
			}
		});
		stage.after(100, () -> {
			stage.check(skulls[0] == 0 && cow.getHealth() == cow.getMaxHealth(), "its other heads went for the cow by themselves");
			told[0] = true;
			click(player);
			Stage.press(player, Stage.AHEAD);
		});
		double[] from = new double[1];
		stage.after(101, () -> from[0] = wither.getZ());
		stage.after(161, () -> {
			stage.check(skulls[1] > 0, "a right click brought no blue skull");
			stage.check(wither.getZ() - from[0] > 3, "told to go for three seconds, it went " + (wither.getZ() - from[0]));
			stage.done(player);
		});
	}

	/** The ones whose own thinking has to be got round before they do it, each at a cow of its own. */
	@GameTest(maxTicks = 1650)
	public void whatFightsFromAfarHitsWhatItIsPointedAt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		Map<String, EntityType<? extends Mob>> kinds = Map.of("breeze", EntityTypes.BREEZE, "ghast", EntityTypes.GHAST, "shulker", EntityTypes.SHULKER, "warden", EntityTypes.WARDEN);
		Map<String, Mob> cows = new TreeMap<>();
		List<ServerPlayer> players = new ArrayList<>();
		int x = -12;
		for (String name : new TreeSet<>(kinds.keySet())) {
			ServerPlayer player = stage.player(name, x, -12);
			Mob mob = stage.mob(kinds.get(name), x, 0, -8);
			Mob cow = stage.mob(EntityTypes.COW, x, 0, 0);
			cow.setNoAi(true);
			cows.put(name, cow);
			players.add(player);
			stage.be(player, mob);
			Vec3 way = cow.getBoundingBox().getCenter().subtract(mob.getEyePosition());
			player.forceSetRotation(0F, false, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
			x += 8;
		}
		Set<String> struck = new TreeSet<>();
		helper.onEachTick(() -> cows.forEach((name, cow) -> {
			if (cow.getHealth() < cow.getMaxHealth()) struck.add(name);
		}));
		// A shulker's bullet finds its own way there, and takes its time.
		for (int ticks = 5; ticks < 400; ticks += 110) stage.after(ticks, () -> players.forEach(Doing::click));
		boolean[] over = new boolean[1];
		helper.onEachTick(() -> {
			if (over[0] || !struck.equals(kinds.keySet())) return;
			over[0] = true;
			stage.done(players.toArray(ServerPlayer[]::new));
		});
		stage.after(450, () -> stage.check(over[0], "only these struck theirs: " + struck));
	}

	@GameTest(maxTicks = 1650)
	public void whatIsSlowOrSwimsGetsAboutOnLand(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		List<EntityType<? extends Mob>> kinds = List.of(EntityTypes.AXOLOTL, EntityTypes.CAMEL, EntityTypes.FROG, EntityTypes.SNIFFER, EntityTypes.TURTLE);
		Map<Mob, Double> from = new LinkedHashMap<>();
		List<ServerPlayer> players = new ArrayList<>();
		int x = -12;
		for (EntityType<? extends Mob> kind : kinds) {
			players.add(stage.player("Walks" + players.size(), x, -12));
			Mob mob = stage.mob(kind, x, 0, -8);
			if (mob instanceof Camel camel) camel.sitDown();
			from.put(mob, mob.getZ());
			x += 6;
		}
		// In a world younger than it takes a camel to get up, none has got up yet.
		stage.after(60, () -> {
			Iterator<Mob> mobs = from.keySet().iterator();
			for (ServerPlayer player : players) {
				Mob mob = mobs.next();
				stage.be(player, mob);
				from.put(mob, mob.getZ());
				Stage.press(player, Stage.AHEAD);
			}
		});
		stage.after(121, () -> {
			from.forEach((mob, z) -> stage.check(mob.getZ() - z > 3, "told to go for three seconds, " + mob + " went " + (mob.getZ() - z)));
			stage.done(players.toArray(ServerPlayer[]::new));
		});
	}

	@GameTest(maxTicks = 1650)
	public void anEndermanTakesABlockAndPutsItDown(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Digger", 0, -12);
		Enderman enderman = stage.mob(EntityTypes.ENDERMAN, 0, 0, 0);
		BlockPos dirt = stage.middle.offset(0, 1, 2), stone = stage.middle.offset(0, 1, -2), guarded = stage.middle.offset(-2, 1, 0);
		for (BlockPos pos : List.of(dirt, guarded)) stage.level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
		stage.level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
		PlayerBlockBreakEvents.BEFORE.register((level, who, pos, state, holds) -> !(level == stage.level && pos.equals(guarded)));
		stage.be(player, enderman);
		stage.after(5, () -> strikeAt(player, enderman, stone));
		stage.after(8, () -> stage.check(enderman.getCarriedBlock() == null && stage.level.getBlockState(stone).is(Blocks.STONE), "it took stone, which no enderman does"));
		stage.after(30, () -> strikeAt(player, enderman, guarded));
		stage.after(33, () -> stage.check(enderman.getCarriedBlock() == null && stage.level.getBlockState(guarded).is(Blocks.DIRT), "it took what its player may not break"));
		stage.after(55, () -> strikeAt(player, enderman, dirt));
		stage.after(58, () -> stage.check(stage.level.getBlockState(dirt).isAir() && enderman.getCarriedBlock() != null && enderman.getCarriedBlock().is(Blocks.DIRT), "it did not take the dirt, and holds " + enderman.getCarriedBlock()));
		stage.after(80, () -> strikeAt(player, enderman, stone));
		stage.after(83, () -> stage.check(enderman.getCarriedBlock() == null && stage.level.getBlockState(stone.south()).is(Blocks.DIRT), "it did not put the dirt down against the stone, and holds " + enderman.getCarriedBlock()));
		stage.after(84, () -> stage.done(player));
	}

	/** The test's own data has endermen hold oak slabs and barrels, as other mods' has them hold theirs. */
	@GameTest(maxTicks = 1650)
	public void anEndermanTakesNothingItCannotGiveBackWhole(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Halver", 0, -12);
		Enderman enderman = stage.mob(EntityTypes.ENDERMAN, 0, 0, 0);
		BlockState pair = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
		Map<BlockPos, BlockState> whole = Map.of(stage.middle.offset(0, 1, 2), pair, stage.middle.offset(0, 1, -2), Blocks.BARREL.defaultBlockState());
		BlockPos one = stage.middle.offset(2, 1, 0);
		whole.forEach(stage.level::setBlockAndUpdate);
		stage.level.setBlockAndUpdate(one, Blocks.OAK_SLAB.defaultBlockState());
		stage.be(player, enderman);
		List<BlockState> taken = new ArrayList<>();
		int ticks = 5;
		for (BlockPos pos : whole.keySet()) {
			stage.after(ticks, () -> strikeAt(player, enderman, pos));
			stage.after(ticks + 3, () -> {
				if (stage.level.getBlockState(pos) != whole.get(pos) || enderman.getCarriedBlock() != null) taken.add(whole.get(pos));
				enderman.setCarriedBlock(null);
			});
			ticks += 25;
		}
		stage.after(ticks, () -> {
			stage.check(taken.isEmpty(), "it took " + taken);
			Vec3 way = Vec3.atBottomCenterOf(one).add(0, 0.25, 0).subtract(enderman.getEyePosition());
			player.forceSetRotation((float) Math.toDegrees(Math.atan2(-way.x, way.z)), false, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
			Controls.took(player, Controls.Click.LEFT);
		});
		stage.after(ticks + 3, () -> {
			stage.check(stage.level.getBlockState(one).isAir() && enderman.getCarriedBlock() != null && enderman.getCarriedBlock().is(Blocks.OAK_SLAB), "it did not take a single slab, and holds " + enderman.getCarriedBlock());
			stage.done(player);
		});
	}

	private static void strikeAt(ServerPlayer player, Mob mob, BlockPos at) {
		Vec3 way = Vec3.atCenterOf(at).subtract(mob.getEyePosition());
		player.forceSetRotation((float) Math.toDegrees(Math.atan2(-way.x, way.z)), false, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
		Controls.took(player, Controls.Click.LEFT);
	}

	private static int ages(Stage stage) {
		int ages = 0;
		for (BlockPos pos : BlockPos.betweenClosed(stage.middle.offset(-1, 0, -1), stage.middle.offset(1, 0, 1))) {
			if (stage.level.getBlockState(pos).is(Blocks.WHEAT)) ages += stage.level.getBlockState(pos).getValue(CropBlock.AGE);
		}
		return ages;
	}

	@GameTest(maxTicks = 1650)
	public void aFrogPullsInWhatItLooksAt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Ribbit", 0, -12), other = stage.player("Croak", 8, -12);
		Mob frog = stage.mob(EntityTypes.FROG, 0, 0, -8), eater = stage.mob(EntityTypes.FROG, 8, 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, -4);
		cow.setNoAi(true);
		MagmaCube cube = stage.mob(EntityTypes.MAGMA_CUBE, 8, 0, -6);
		cube.setSize(1, true);
		cube.setNoAi(true);
		stage.be(player, frog);
		stage.be(other, eater);
		double from = cow.getZ();
		stage.after(3, () -> {
			cow.setNoAi(false);
			float down = (float) Math.toDegrees(Math.atan2(eater.getEyeY() - cube.getY(0.5), 2));
			other.forceSetRotation(0F, false, down, false);
			click(player);
			click(other);
		});
		stage.after(20, () -> {
			stage.check(from - cow.getZ() > 0.8, "it pulled the cow in only " + (from - cow.getZ()));
			stage.check(cow.getHealth() == cow.getMaxHealth(), "it bit the cow");
			stage.check(cube.isRemoved(), "it did not swallow the magma cube");
			stage.check(stage.level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.middle).inflate(14)).stream().anyMatch(item -> item.getItem().toString().contains("froglight")),
				"the magma cube left no froglight");
			stage.done(player, other);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aDolphinLeavesTheWaterAndSpeedsThoseNearIt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		pool(stage);
		ServerPlayer player = stage.player("Flipper", 0, -12), swimmer = stage.player("Swimmer", 4, 0);
		Mob dolphin = stage.mob(EntityTypes.DOLPHIN, 0, 4.5, -5);
		stage.be(player, dolphin);
		double[] top = new double[1];
		helper.onEachTick(() -> top[0] = Math.max(top[0], dolphin.getY() - stage.middle.getY()));
		stage.after(10, () -> {
			swimmer.teleportTo(stage.level, stage.middle.getX() + 3.5, stage.middle.getY() + 3, stage.middle.getZ() + 0.5, java.util.Set.of(), 0F, 0F, true);
			swimmer.baseTick();
			click(player);
			stage.check(swimmer.hasEffect(MobEffects.DOLPHINS_GRACE), "a swimmer beside it is no quicker, in water: " + swimmer.isInWater());
		});
		stage.after(50, () -> {
			stage.check(top[0] > 7, "with the water's top at 6, it got to " + top[0]);
			stage.done(player, swimmer);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aSquidShootsOff(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		pool(stage);
		ServerPlayer player = stage.player("Inky", 0, -12);
		Mob squid = stage.mob(EntityTypes.SQUID, 0, 2, -5);
		stage.be(player, squid);
		double[] from = new double[1];
		stage.after(5, () -> {
			from[0] = squid.getZ();
			click(player);
		});
		stage.after(20, () -> {
			stage.check(squid.getZ() - from[0] > 3, "it went " + (squid.getZ() - from[0]));
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1900)
	public void aPufferfishPuffsUpAndDownAgain(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		pool(stage);
		ServerPlayer player = stage.player("Puffer", 0, -12);
		Pufferfish fish = stage.mob(EntityTypes.PUFFERFISH, 0, 2, 0);
		Mob cow = stage.mob(EntityTypes.COW, 0, 2, 0.6);
		cow.setNoAi(true);
		stage.be(player, fish);
		stage.after(10, () -> {
			stage.check(cow.getHealth() == cow.getMaxHealth(), "it stings before it is puffed up");
			fish.snapTo(cow.position().add(0, 0.5, -0.7));
			click(player);
		});
		stage.after(25, () -> {
			stage.check(cow.hasEffect(MobEffects.POISON), "what touches it is not poisoned, the fish at " + fish.position() + " and the cow at " + cow.position());
			cow.discard();
		});
		stage.after(70, () -> stage.check(fish.getPuffState() == 2, "it is puffed up to " + fish.getPuffState()));
		stage.after(280, () -> {
			stage.check(fish.getPuffState() == 0, "it stays puffed up to " + fish.getPuffState());
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1650)
	public void aRavagerRoarsAndAParrotCopies(GameTestHelper helper) {
		Stage stage = new Stage(helper), perch = new Stage(helper, stage);
		ServerPlayer player = stage.player("Roarer", 0, -12), copier = perch.player("Copier", 0, -12);
		Mob ravager = stage.mob(EntityTypes.RAVAGER, 0, 0, -6);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, -2);
		cow.setNoAi(true);
		Mob parrot = perch.mob(EntityTypes.PARROT, 0, 1, -6);
		stage.be(player, ravager);
		perch.be(copier, parrot);
		double from = cow.getZ();
		perch.after(5, () -> {
			cow.setNoAi(false);
			click(player);
			perch.check(!AnimalMoves.move(Controls.of(copier)), "it copied a monster with none near");
			perch.mob(EntityTypes.ZOMBIE, 0, 0, 4).setNoAi(true);
			perch.check(AnimalMoves.move(Controls.of(copier)), "it did not copy the zombie");
		});
		perch.after(35, () -> {
			perch.check(cow.getHealth() < cow.getMaxHealth() && cow.getZ() - from > 1, "a roar left the cow with " + cow.getHealth() + ", " + (cow.getZ() - from) + " off");
			stage.level.getEntitiesOfClass(Mob.class, new AABB(stage.middle).inflate(24)).forEach(Mob::discard);
			perch.done(player, copier);
		});
	}
}
