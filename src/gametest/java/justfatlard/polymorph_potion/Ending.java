package justfatlard.polymorph_potion;

import java.util.List;
import justfatlard.pandorical.api.Home;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.phys.Vec3;

/** Every way it ends, and that each puts everything back. */
public class Ending {
	private static void backAt(Stage stage, ServerPlayer player, Vec3 body) {
		stage.check(Controls.of(player) == null && !player.isPassenger(), "still a mob");
		stage.check(player.position().distanceTo(body) < 1, "back at " + player.position() + " and not at their body, " + body);
		stage.check(player.getAttributeValue(Attributes.SCALE) == 1, "left at size " + player.getAttributeValue(Attributes.SCALE));
		stage.check(player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) > 4, "left with no reach");
		stage.check(!player.hasAttached(Away.BODY), "still down as away from their body");
		stage.check(stage.level.getEntitiesOfClass(Body.class, new net.minecraft.world.phys.AABB(stage.middle).inflate(20), body2 -> !body2.isRemoved()).isEmpty(), "their body is still lying there");
		stage.check(stage.level.getEntitiesOfClass(Body.Hold.class, new net.minecraft.world.phys.AABB(stage.middle).inflate(20)).isEmpty(), "something of their body is still there to hit");
	}

	/** Whatever has a name is somebody's, and a villager's trade is everybody's. */
	@GameTest(maxTicks = 1600)
	public void whatHasANameOrAJobOutlivesIt(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Hamlet", 0, -8), other = stage.player("Reaper", 6, -8);
		Mob pig = stage.mob(EntityTypes.PIG, 0, 0, 0);
		pig.setCustomName(Component.literal("Yorick"));
		Villager farmer = stage.mob(EntityTypes.VILLAGER, 6, 0, 0);
		farmer.setVillagerData(farmer.getVillagerData().withProfession(
			stage.level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.FARMER)));
		stage.be(player, pig);
		stage.be(other, farmer);
		Vec3 sty = pig.position(), field = farmer.position();
		stage.after(1, () -> List.of(player, other).forEach(who -> Stage.press(who, Stage.AHEAD)));
		stage.after(60, () -> {
			for (Mob mob : List.of(pig, farmer)) mob.hurtServer(stage.level, stage.level.damageSources().generic(), 1000F);
			stage.check(Controls.of(player) == null && Controls.of(other) == null, "still what would have died");
			stage.check(pig.isAlive() && farmer.isAlive(), "one of them died of it");
			stage.check(pig.position().distanceTo(sty) < 0.6 && farmer.position().distanceTo(field) < 0.6, "not back where they were: " + pig.position() + ", " + farmer.position());
			stage.check(farmer.getVillagerData().profession().is(VillagerProfession.FARMER), "the farmer is no farmer now");
			stage.done(player, other);
		});
	}

	@GameTest(maxTicks = 1580)
	public void sneakHeldAndNotTapped(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Sneaker", 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, 0);
		Vec3 body = player.position();
		stage.be(player, cow);
		stage.after(5, () -> Stage.press(player, Stage.SNEAK));
		stage.after(9, () -> Stage.press(player, Stage.STILL));
		stage.after(20, () -> {
			stage.check(Controls.of(player) != null, "a tap of sneak ended it");
			Stage.press(player, Stage.SNEAK);
		});
		stage.after(45, () -> {
			backAt(stage, player, body);
			stage.check(cow.isAlive() && !cow.isVehicle(), "the cow did not come out of it");
			stage.done(player);
		});
	}

	/** Down on the ground clear of a wall behind them, all of them there to be hit, and awake at the first blow, game mode or no. */
	@GameTest(maxTicks = 1640)
	public void theBodyLiesLimpAndWakesAtABlow(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Limp", 0, -8), creative = stage.player("LimpMaker", 6, -8), other = stage.player("Poker", 0, -5);
		stage.fill(-2, 0, -9, 2, 2, -9, net.minecraft.world.level.block.Blocks.STONE);
		creative.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		Vec3 at = player.position(), makerAt = creative.position();
		stage.be(player, stage.mob(EntityTypes.COW, 0, 0, 6));
		stage.be(creative, stage.mob(EntityTypes.COW, 6, 0, 6));
		stage.after(80, () -> {
			Body body = Controls.of(player).body;
			var box = body.getBoundingBox();
			stage.check(body.getPose() == net.minecraft.world.entity.Pose.SLEEPING, "their body is " + body.getPose());
			stage.check(Math.max(box.getXsize(), box.getZsize()) > 1.4 && box.getYsize() < 0.6, "their body takes up " + box);
			stage.check(stage.level.noCollision(box.deflate(0.01)), "their body lies in the wall: " + box);
			stage.check(Math.abs(box.minY - at.y) < 0.02, "their body is " + (box.minY - at.y) + " off the ground");
			stage.check(body.position().distanceTo(at) < 0.5, "their body moved to " + body.position());
			var holds = stage.level.getEntitiesOfClass(Body.Hold.class, box.inflate(0.5));
			stage.check(holds.size() == 3 && holds.stream().allMatch(hold -> hold.getBoundingBox().intersects(box)), "to be hit by there is " + holds);
			Controls.of(creative).body.hurtServer(stage.level, stage.level.damageSources().generic(), 1F);
			stage.check(Controls.of(creative) == null && creative.position().distanceTo(makerAt) < 1, "a blow to a creative player's body did not wake them");

			float before = player.getHealth();
			other.attack(holds.getLast());
			backAt(stage, player, at);
			stage.check(player.getHealth() < before, "a fist to the body did not reach them");
			stage.done(player, creative, other);
		});
	}

	/** Late enough that a player who has just joined can be hurt. */
	@GameTest(maxTicks = 1620)
	public void aBlowToTheBodyIsTheirs(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Struck", 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, 6);
		Vec3 at = player.position();
		stage.be(player, cow);
		stage.after(80, () -> {
			Body body = Controls.of(player).body;
			float before = player.getHealth();
			body.hurtServer(stage.level, stage.level.damageSources().generic(), 4F);
			backAt(stage, player, at);
			stage.check(player.getHealth() == before - 4, "a blow of 4 took them from " + before + " to " + player.getHealth());
			stage.done(player);
		});
	}

	@GameTest(maxTicks = 1560)
	public void theMobsDeathIsNotTheirs(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Slain", 0, -8), owner = stage.player("WolfFriend", 5, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, 0);
		Wolf wolf = stage.mob(EntityTypes.WOLF, 5, 0, 0);
		wolf.tame(owner);
		wolf.setOrderedToSit(true);
		Vec3 body = player.position(), kennel = wolf.position();
		stage.be(player, cow);
		stage.be(owner, wolf);
		stage.check(!wolf.isOrderedToSit(), "a wolf told to go is still told to sit");
		stage.after(1, () -> Stage.press(owner, Stage.AHEAD));
		stage.after(30, () -> {
			stage.check(wolf.position().distanceTo(kennel) > 3, "the wolf went nowhere to come back from: " + wolf.position());
			cow.hurtServer(stage.level, stage.level.damageSources().generic(), 1000F);
			wolf.hurtServer(stage.level, stage.level.damageSources().generic(), 1000F);
		});
		stage.after(33, () -> {
			backAt(stage, player, body);
			stage.check(player.getHealth() == player.getMaxHealth(), "the cow's death hurt them");
			stage.check(cow.isDeadOrDying(), "a wild cow was kept from dying");
			stage.check(Controls.of(owner) == null, "still the wolf that would have died");
			stage.check(wolf.isAlive() && wolf.getHealth() > 0, "their own wolf died of being them");
			stage.check(wolf.position().distanceTo(kennel) < 0.6 && wolf.isOrderedToSit(), "the wolf is not back sitting where it was: " + wolf.position());
			stage.done(player, owner);
		});
	}

	@GameTest(maxTicks = 1540)
	public void leavingTheServer(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Leaver", 0, -8);
		Mob cow = stage.mob(EntityTypes.COW, 0, 0, 8);
		Vec3 body = player.position();
		stage.be(player, cow);
		stage.after(5, () -> {
			ServerSmoke.leave(player);
			stage.check(player.position().distanceTo(body) < 1, "saved at " + player.position() + " and not at their body");
			stage.check(!player.hasAttached(Away.BODY), "saved as if the server had crashed");
			stage.check(cow.isAlive() && Controls.of(cow) == null, "the cow is still held by somebody gone");
			stage.done();
		});
	}

	/** What a crash leaves: somebody saved on a seat a way off, with where their body was. */
	@GameTest(maxTicks = 1540)
	public void afterACrash(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Crashed", 0, -8);
		Vec3 body = player.position();
		player.setAttached(Away.BODY, Home.of(player));
		player.teleportTo(body.x + 6, body.y, body.z + 10);
		var seat = new net.minecraft.world.entity.Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, stage.level);
		seat.addTag(Seat.TAG);
		seat.setPos(player.position());
		stage.level.addFreshEntity(seat);
		player.startRiding(seat, true, false);
		Away.recover(player);
		backAt(stage, player, body);
		stage.check(seat.isRemoved(), "the seat is still there");

		Mob pig = stage.mob(EntityTypes.PIG, 4, 0, 4);
		Vec3 sty = pig.position();
		pig.setAttached(Away.FROM, Away.of(pig));
		pig.teleportTo(sty.x - 8, sty.y, sty.z);
		Away.sendHome(pig);
		stage.check(pig.position().distanceTo(sty) < 0.5, "a stray was not sent home");
		stage.done(player);
	}

	/** Moved by a command or another mod: that is where they meant to be. */
	@GameTest(maxTicks = 1540)
	public void movedElsewhere(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Summoned", 0, -10);
		stage.be(player, stage.mob(EntityTypes.COW, 0, 0, -6));
		Vec3 to = new Vec3(stage.middle.getX() + 0.5, stage.middle.getY(), stage.middle.getZ() + 12.5);
		stage.after(5, () -> player.teleportTo(stage.level, to.x, to.y, to.z, java.util.Set.of(), 0F, 0F, true));
		stage.after(8, () -> {
			backAt(stage, player, to);
			stage.done(player);
		});
	}
}
