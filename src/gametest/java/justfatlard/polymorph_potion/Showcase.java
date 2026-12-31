package justfatlard.polymorph_potion;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.polymorph_potion.mixin.MobAccess;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Being a fox with a real client: thrown, walked and barked with real keys, and pictured looking back at one's own body. */
public final class Showcase implements FabricClientGameTest {
	private static Mob fox;
	private static Enderman taker;
	/** All that is wrong, told at the end: one look with a real client is dear. */
	private static final List<String> WRONG = new CopyOnWriteArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, 20261229L)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			Pictures.stage(context, server, Pictures.MORNING);
			// Near first: the search asks the generator for every block it weighs.
			BlockPos ground = null;
			for (int reach = 160; ground == null && reach <= 1280; reach *= 2) {
				int within = reach;
				ground = server.computeOnServer(s -> Pictures.flattest(s.overworld(), BlockPos.ZERO, "minecraft:plains", within, 16));
			}
			if (ground == null) throw new AssertionError("no level plains anywhere near");
			BlockPos middle = ground;
			server.runCommand("tp @a %d 140 %d".formatted(middle.getX(), middle.getZ()));
			Pictures.settle(context, connection);

			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				Pictures.clearAround(level, Pictures.ground(level, middle.getX(), middle.getZ()), 9, 8);
				ServerPlayer player = connection.getServerPlayer();
				player.setGameMode(GameType.SURVIVAL);
				Vec3 at = Vec3.atBottomCenterOf(Pictures.ground(level, middle.getX(), middle.getZ()));
				player.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0F, 20F, true);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Main.POTIONS.getFirst()));
				// To one side of them, so that they fall across the view it has of them later.
				fox = put(level, EntityTypes.FOX, middle.getX() + 3, middle.getZ());
				// It would run from whoever comes near.
				((MobAccess) fox).polymorph$goals().removeAllGoals(goal -> true);
				for (int i = 0; i < 3; i++) put(level, EntityTypes.CHICKEN, middle.getX() - 3 + i * 3, middle.getZ() - 5).setNoAi(true);
			});
			context.waitTicks(20);
			context.runOnClient(client -> {
				if (client.gui.hud.isHidden()) client.gui.hud.toggle();
			});

			server.runOnServer(s -> connection.getServerPlayer().lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, fox.position()));
			context.waitTicks(3);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(30);
			server.runOnServer(s -> {
				Control control = Controls.of(connection.getServerPlayer());
				if (control != null && control.mob == fox) return;
				ServerPlayer player = connection.getServerPlayer();
				WRONG.add("a potion thrown with the use key did not make them the fox: in hand " + player.getMainHandItem() + ", refused with "
					+ Refusals.of(player, fox) + ", lying about " + s.overworld().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12)) + ", the fox " + fox);
				check(Controls.start(player, fox, Main.TICKS[0]), "nor could they be made it");
			});
			context.runOnClient(client -> {
				check(client.player.isPassenger(), "the client does not know it is riding along");
				check(client.level.getEntity(fox.getId()) != null, "the client has no fox to draw from outside");
				check(!drawn(client, fox.getId()), "the fox is drawn round its own player's eyes");
				check(!client.player.getMainHandItem().isEmpty(), "nothing in hand says what a right click does");
			});

			context.runOnClient(client -> hearts(client, fox.getHealth(), fox.getMaxHealth(), "as the fox"));
			server.runOnServer(s -> fox.setHealth(3F));
			context.waitTicks(5);
			context.runOnClient(client -> hearts(client, 3F, fox.getMaxHealth(), "as the fox, hurt"));
			server.runOnServer(s -> fox.setHealth(fox.getMaxHealth()));

			// Away from the body with the forward key, then round to look at it.
			Vec3 from = server.computeOnServer(s -> fox.position());
			context.getInput().lookAt(0F, 0F);
			context.getInput().holdKeyFor(options -> options.keyUp, 25);
			context.waitTicks(10);
			Vec3 gone = server.computeOnServer(s -> fox.position().subtract(from));
			check(gone.z > 1.5, "the forward key for a second and a quarter took the fox " + gone);
			context.runOnClient(client -> {
				Vec3 off = client.player.getEyePosition().subtract(fox.getEyePosition());
				check(off.length() < 0.6, "the client's eyes are " + off + " from the fox's");
			});
			int wait = server.computeOnServer(s -> Controls.of(connection.getServerPlayer()) instanceof Control control ? control.moveWait : -1);
			check(wait == 0, "it has pounced already");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(3);
			check(server.computeOnServer(s -> Controls.of(connection.getServerPlayer()) instanceof Control control ? control.moveWait : -1) > 0, "the use key did not reach the fox");
			context.waitTicks(45);
			context.getInput().pressKey(options -> options.keySwapOffhand);
			context.waitTicks(3);
			check(server.computeOnServer(s -> Controls.of(connection.getServerPlayer()) instanceof Control control ? control.moveWait : -1) > 0, "the swap key did not reach the fox");
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(3);
			check(server.computeOnServer(s -> Controls.of(connection.getServerPlayer()) instanceof Control control ? control.attackWait : -1) > 0, "the attack key did not reach the fox");

			// Down again from the pounce.
			context.waitTicks(40);
			Vec3 body = server.computeOnServer(s -> Controls.of(connection.getServerPlayer()) instanceof Control control ? control.body.getBoundingBox().getCenter().subtract(fox.position()) : Vec3.ZERO);
			float towards = (float) Math.toDegrees(Math.atan2(-body.x, body.z));
			context.getInput().lookAt(towards, -4F);
			context.getInput().holdKeyFor(options -> options.keyUp, 8);
			context.waitTicks(70);
			context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
			Pictures.shoot(context, connection, "fox");

			// From outside, the fox and not its player.
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			context.waitTicks(10);
			context.runOnClient(client -> {
				check(drawn(client, fox.getId()), "from outside the fox is not drawn");
				check(!drawn(client, client.player.getId()), "from outside its player is drawn too");
			});
			context.takeScreenshot("fox-from-outside");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			context.waitTicks(3);

			context.getInput().holdKeyFor(options -> options.keyShift, 25);
			context.waitTicks(10);
			server.runOnServer(s -> {
				check(Controls.of(connection.getServerPlayer()) == null, "sneak held did not end it");
				check(connection.getServerPlayer().getInventory().getSelectedItem().isEmpty(), "they came back holding something");
			});
			context.runOnClient(client -> {
				check(!client.player.isPassenger(), "the client thinks it is riding still");
				hearts(client, 20F, 20F, "themselves again");
				check(client.player.getMainHandItem().isEmpty(), "the fox's egg is still in their hand");
				check(client.level.getEntity(fox.getId()) != null && drawn(client, fox.getId()), "the fox did not come back into view");
				check(drawn(client, client.player.getId()), "they are not drawn as themselves again");
			});

			server.runOnServer(s -> connection.getServerPlayer().setItemInHand(InteractionHand.MAIN_HAND, Main.DRINKS.getFirst().of(EntityTypes.CHICKEN)));
			context.waitTicks(5);
			context.getInput().holdKeyFor(options -> options.keyUse, 40);
			context.waitTicks(10);
			server.runOnServer(s -> {
				Control control = Controls.of(connection.getServerPlayer());
				check(control != null && control.mob.getType() == EntityTypes.CHICKEN, "a potion drunk with the use key did not make them a chicken: in hand " + connection.getServerPlayer().getMainHandItem());
			});
			enderman(context, server, connection);
		}
		if (!WRONG.isEmpty()) throw new AssertionError(String.join("; ", WRONG));
	}

	/** Takes a block with the attack key, is seen holding it, and puts it down with the same key. */
	private static void enderman(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		BlockPos dirt = server.computeOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			if (Controls.of(player) instanceof Control control) Controls.end(control, Controls.Ending.STOPPED);
			ServerLevel level = s.overworld();
			BlockPos at = Pictures.ground(level, player.getBlockX(), player.getBlockZ() + 4);
			taker = (Enderman) put(level, EntityTypes.ENDERMAN, at.getX(), at.getZ());
			level.setBlockAndUpdate(at.south(2), Blocks.DIRT.defaultBlockState());
			check(Controls.start(player, taker, Main.TICKS[0]), "could not be the enderman");
			return at.south(2);
		});
		context.waitTicks(20);
		Vec3 way = server.computeOnServer(s -> Vec3.atCenterOf(dirt).subtract(taker.getEyePosition()));
		context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(10);
		check(server.computeOnServer(s -> s.overworld().getBlockState(dirt).isAir() && taker.getCarriedBlock() != null && taker.getCarriedBlock().is(Blocks.DIRT)),
			"the attack key did not have the enderman take the dirt");
		context.runOnClient(client -> {
			check(client.level.getBlockState(dirt).isAir(), "the client still sees the dirt it took");
			client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		context.waitTicks(15);
		context.takeScreenshot("enderman-with-dirt");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(10);
		check(server.computeOnServer(s -> taker.getCarriedBlock() == null), "the attack key did not have it put the dirt down");
		context.runOnClient(client -> check(BlockPos.betweenClosedStream(dirt.offset(-2, -1, -2), dirt.offset(2, 1, 2)).anyMatch(pos -> client.level.getBlockState(pos).is(Blocks.DIRT)),
			"the client does not see the dirt put down"));
		context.takeScreenshot("enderman-put-down");
	}

	private static void hearts(net.minecraft.client.Minecraft client, float health, float most, String when) {
		check(client.player.getHealth() == health && client.player.getMaxHealth() == most,
			when + ", the hearts shown are " + client.player.getHealth() + " of " + client.player.getMaxHealth() + ", not " + health + " of " + most);
	}

	/** Whether it would be drawn, asked with a view that takes in everything. */
	private static boolean drawn(net.minecraft.client.Minecraft client, int id) {
		var entity = client.level.getEntity(id);
		if (entity == null) return false;
		Vec3 at = entity.position();
		var all = new net.minecraft.client.renderer.culling.Frustum(new org.joml.Matrix4f(), new org.joml.Matrix4f().ortho(-64, 64, -64, 64, -64, 64));
		all.prepare(at.x, at.y, at.z);
		return client.getEntityRenderDispatcher().shouldRender(entity, all, at.x, at.y, at.z, 1F);
	}

	private static Mob put(ServerLevel level, EntityType<? extends Mob> type, int x, int z) {
		Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x + 0.5, Pictures.ground(level, x, z).getY(), z + 0.5, 180F, 0F);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		return mob;
	}

	private static void check(boolean so, String otherwise) {
		if (!so) WRONG.add(otherwise);
	}
}
