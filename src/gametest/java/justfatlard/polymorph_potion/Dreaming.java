package justfatlard.polymorph_potion;

import justfatlard.pandorical.api.DreamApi;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The dream: near somebody, harmless, over without trace; and nobody visited who would rather not be. */
public class Dreaming {
	@GameTest(maxTicks = 1600)
	public void nearSomebodyAndHarmless(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		stage.fill(-34, -1, -34, 34, -1, 34, Blocks.STONE);
		ServerPlayer dreamer = stage.player("Dreamer", 0, 0);
		Vec3 lay = dreamer.position();
		stage.check(PandoricalApi.dreams().dreamNow(dreamer, PolymorphDream.ID), "could not dream it");
		Control control = Controls.of(dreamer);
		stage.check(control != null && control.dream, "dreaming, and not a mob");
		Mob mob = control.mob;
		stage.check(mob.is(PolymorphDream.DREAMED), "dreamt of being " + mob);
		stage.check(!mob.shouldBeSaved(), "a dream's mob would be saved with the world");
		double near = dreamer.level().getServer().getPlayerList().getPlayers().stream().filter(one -> one != dreamer || dreamer.level().getServer().getPlayerCount() == 1)
			.filter(one -> one.level() == mob.level()).mapToDouble(one -> Math.sqrt(one.distanceToSqr(mob))).min().orElse(0);
		stage.check(near < 45, "nobody is within " + near + " of it");

		Mob pig = stage.mob(EntityTypes.PIG, 3, 0, 0);
		pig.hurtServer(stage.level, stage.level.damageSources().mobAttack(mob), 5F);
		stage.check(pig.getHealth() == pig.getMaxHealth(), "a dream hurt somebody");
		var farm = stage.middle.offset(5, -1, 5);
		stage.level.setBlockAndUpdate(farm, Blocks.FARMLAND.defaultBlockState());
		((net.minecraft.world.level.block.FarmlandBlock) Blocks.FARMLAND).turnToBaseBlock(mob, stage.level.getBlockState(farm), stage.level, farm);
		stage.check(stage.level.getBlockState(farm).is(Blocks.FARMLAND), "a dream trampled a field");

		stage.after(10, () -> {
			stage.check(PandoricalApi.dreams().dreaming(dreamer, PolymorphDream.ID), "it did not last half a second: " + mob + ", " + mob.getRemovalReason() + ", health " + mob.getHealth());
			stage.check(PandoricalApi.dreams().wake(dreamer, DreamApi.Waking.PLAYER), "would not wake");
			stage.check(mob.isRemoved(), "the mob outlasts the dream");
			stage.check(Controls.of(dreamer) == null && !PandoricalApi.dreams().dreaming(dreamer), "awake, and dreaming still");
			stage.check(dreamer.position().distanceTo(lay) < 2, "woke at " + dreamer.position());
			stage.done(dreamer);
		});
	}

	/** Killed in it, or gone off as a creeper: awake, and nothing dropped, hurt or broken. */
	@GameTest(maxTicks = 1560)
	public void aDreamCreeperIsAllNoise(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer dreamer = stage.player("Banger", 0, -8);
		Mob pig = stage.mob(EntityTypes.PIG, 1, 0, 6);
		for (var type : java.util.List.of(EntityTypes.CREEPER, EntityTypes.SHEEP)) {
			Mob mob = type.create(stage.level, EntitySpawnReason.EVENT);
			mob.snapTo(stage.middle.getX() + 0.5, stage.middle.getY(), stage.middle.getZ() + 6.5);
			stage.level.addFreshEntity(mob);
			stage.check(Controls.dream(dreamer, mob, 200, null), "could not dream a " + type);
			if (type == EntityTypes.CREEPER) Controls.took(dreamer, Controls.Click.RIGHT);
			else mob.hurtServer(stage.level, stage.level.damageSources().generic(), 1000F);
			stage.check(Controls.of(dreamer) == null && mob.isRemoved(), "still a " + type);
		}
		stage.after(35, () -> {
			stage.check(pig.isAlive() && pig.getHealth() == pig.getMaxHealth(), "the pig beside it was hurt");
			stage.check(!stage.level.getBlockState(stage.middle.offset(0, -1, 6)).isAir(), "it broke the floor");
			stage.check(stage.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(stage.middle).inflate(12)).isEmpty(), "a dream left something behind");
			stage.done(dreamer);
		});
	}

	@GameTest(maxTicks = 1540)
	public void nobodyVisitedWhoSaidNo(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer host = stage.player("Hostess", 0, 0);
		stage.after(2, () -> {
			stage.check(PolymorphDream.hosts(host), "somebody up and about is not visited, though they never said no");
			PolymorphDream.visits.set(host, false);
			stage.check(!PolymorphDream.hosts(host), "visited, having said no");
			PolymorphDream.visits.set(host, true);
			Mob cow = stage.mob(EntityTypes.COW, 3, 0, 0);
			stage.be(host, cow);
			stage.check(!PolymorphDream.hosts(host), "somebody away being a cow is visited");
			stage.done(host);
		});
	}
}
