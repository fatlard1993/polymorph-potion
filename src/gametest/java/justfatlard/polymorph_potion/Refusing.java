package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.VisitApi;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Who will not be had, and that the potion comes back. */
public class Refusing {
	private static volatile ServerPlayer visiting;

	@GameTest(maxTicks = 1560)
	public void whoWillNotBeHad(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Refused", -1, -3.5), other = stage.player("Owner", 10, 10);
		Map<String, Mob> not = new LinkedHashMap<>(), may = new LinkedHashMap<>();

		may.put("the wither", stage.mob(EntityTypes.WITHER, -10, 0, 0));
		not.put("the ender dragon", stage.mob(EntityTypes.ENDER_DRAGON, -10, 20, 10));
		Mob named = stage.mob(EntityTypes.PIG, -7, 0, 0);
		named.setCustomName(Component.literal("Hamlet"));
		may.put("a named pig", named);
		may.put("a farmer", villager(stage, VillagerProfession.FARMER, -5));
		may.put("a villager with no job", villager(stage, VillagerProfession.NONE, -3));
		Wolf theirs = stage.mob(EntityTypes.WOLF, -1, 0, 0), mine = stage.mob(EntityTypes.WOLF, 1, 0, 0);
		theirs.tame(other);
		mine.tame(player);
		not.put("somebody else's wolf", theirs);
		may.put("their own wolf", mine);
		Mob ridden = stage.mob(EntityTypes.PIG, 3, 0, 0), rider = stage.mob(EntityTypes.ZOMBIE, 3, 0, 0);
		rider.startRiding(ridden, true, false);
		not.put("a ridden pig", ridden);
		Mob taken = stage.mob(EntityTypes.COW, 5, 0, 0);
		stage.be(other, taken);
		not.put("a cow somebody is already", taken);
		may.put("a wild pig", stage.mob(EntityTypes.PIG, 7, 0, 0));

		List<String> wrong = new ArrayList<>();
		not.forEach((name, mob) -> { if (Refusals.of(player, mob) == null) wrong.add(name + " may be had"); });
		may.forEach((name, mob) -> { if (Refusals.of(player, mob) != null) wrong.add(name + " may not: " + Refusals.of(player, mob).getString()); });
		stage.check(wrong.isEmpty(), wrong.toString());

		ThrownPolymorph thrown = new ThrownPolymorph(stage.level, player, new ItemStack(Main.POTIONS.getFirst()));
		thrown.setPos(theirs.getX(), theirs.getY() + 0.4, theirs.getZ() - 2);
		thrown.shoot(0, 0, 1, 1F, 0F);
		stage.level.addFreshEntity(thrown);
		stage.after(10, () -> {
			stage.check(Controls.of(player) == null, "they are somebody else's wolf");
			stage.check(!stage.level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.middle).inflate(14), item -> item.getItem().is(Main.POTIONS.getFirst())).isEmpty(),
				"the refused potion is spent");
			stage.done(player, other);
		});
	}

	/** Thrown at the ground: whoever threw it and the mob have both to be in the splash. */
	@GameTest(maxTicks = 1580)
	public void bothInTheSplash(GameTestHelper helper) {
		Stage stage = new Stage(helper);
		ServerPlayer dry = stage.player("Dry", 0, -12), wet = stage.player("Wet", 8, -3), alone = stage.player("Alone", -8, -3);
		Mob far = still(stage, 0, 0), near = still(stage, 8, 3);
		still(stage, -8, 6);
		stage.after(2, () -> {
			burst(stage, dry, far.position().add(1.5, 0.5, 0));
			burst(stage, wet, near.position().add(0, 0.5, -3));
			burst(stage, alone, alone.position().add(0, 0.5, 2));
		});
		stage.after(12, () -> {
			stage.check(Controls.of(dry) == null, "a mob was had from outside the splash");
			stage.check(potions(stage, 0) == 1, "the potion they stood too far from did not come back");
			stage.check(Controls.of(wet) instanceof Control control && control.mob == near, "both were in the splash and nothing came of it");
			stage.check(Controls.of(alone) == null, "a mob was had that was not in the splash");
			stage.check(potions(stage, -8) == 0, "a splash with no mob in it was not spent");
			stage.done(dry, wet, alone);
		});
	}

	private static Mob still(Stage stage, double x, double z) {
		Mob pig = stage.mob(EntityTypes.PIG, x, 0, z);
		((justfatlard.polymorph_potion.mixin.MobAccess) pig).polymorph$goals().removeAllGoals(goal -> true);
		return pig;
	}

	private static void burst(Stage stage, ServerPlayer thrower, net.minecraft.world.phys.Vec3 over) {
		ThrownPolymorph thrown = new ThrownPolymorph(stage.level, thrower, new ItemStack(Main.POTIONS.getFirst()));
		thrown.setPos(over);
		thrown.shoot(0, -1, 0, 0.5F, 0F);
		stage.level.addFreshEntity(thrown);
	}

	private static int potions(Stage stage, int x) {
		return stage.level.getEntitiesOfClass(ItemEntity.class, new AABB(stage.middle.offset(x, 0, 0)).inflate(3.5, 3, 8), item -> item.getItem().is(Main.POTIONS.getFirst())).size();
	}

	private static Villager villager(Stage stage, net.minecraft.resources.ResourceKey<VillagerProfession> job, double x) {
		Villager villager = stage.mob(EntityTypes.VILLAGER, x, 0, 0);
		villager.setVillagerData(villager.getVillagerData().withProfession(
			stage.level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(job)));
		return villager;
	}

	/** In an arena, or any other visit, nobody is to be had; and being a mob is itself a visit, so no arena or dream takes them out of it unasked. */
	@GameTest(maxTicks = 1540)
	public void notOnAVisit(GameTestHelper helper) {
		PandoricalApi.visits().register(new VisitApi.Keeper() {
			@Override public Identifier id() { return Identifier.fromNamespaceAndPath("polymorph-potion-gametest", "arena"); }
			@Override public boolean holds(ServerPlayer player) { return player == visiting; }
			@Override public boolean leave(ServerPlayer player, VisitApi.Reason why) { visiting = null; return true; }
		});
		Stage stage = new Stage(helper);
		ServerPlayer player = stage.player("Visitor", 0, -4);
		Mob pig = stage.mob(EntityTypes.PIG, 0, 0, 0);
		visiting = player;
		stage.check(Refusals.of(player, pig) != null, "somebody in an arena may be a pig");
		visiting = null;
		stage.be(player, pig);
		VisitApi.Keeper keeper = PandoricalApi.visits().heldBy(player);
		stage.check(keeper != null && keeper.id().equals(Main.id("controlling")), "being a pig, they are held by " + (keeper == null ? "nobody" : keeper.id()));
		stage.check(PandoricalApi.visits().leave(player, VisitApi.Reason.OUTRANKED) == VisitApi.Result.LEFT && Controls.of(player) == null, "asked to leave it, they are a pig still");
		stage.done(player);
	}
}
