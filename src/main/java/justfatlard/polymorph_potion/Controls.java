package justfatlard.polymorph_potion;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import justfatlard.pandorical.api.DreamApi;
import justfatlard.pandorical.api.Home;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.VisitApi;
import justfatlard.polymorph_potion.mixin.ChunkMapAccess;
import justfatlard.polymorph_potion.mixin.FoxAccess;
import justfatlard.polymorph_potion.mixin.TrackedEntityAccess;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import org.jspecify.annotations.Nullable;

/** Everybody who is a mob just now: how it starts, what goes on, and the one way it ends. */
public final class Controls {
	private Controls() {}

	private static final int SNEAK_TO_STOP = 15;
	/** Farther than this from the seat, something moved them on purpose. */
	private static final double ELSEWHERE = 8;

	enum Ending { OVER, STOPPED, MOB_DIED, BODY_HURT, MOVED, LEAVING, WOKEN }

	private static final Map<UUID, Control> BY_PLAYER = new ConcurrentHashMap<>();
	private static final Map<UUID, Control> BY_MOB = new ConcurrentHashMap<>();

	static @Nullable Control of(ServerPlayer player) {
		return BY_PLAYER.get(player.getUUID());
	}

	static @Nullable Control of(Mob mob) {
		return BY_MOB.get(mob.getUUID());
	}

	// Asked by the mixins, of everything and often, on the client's thread too in singleplayer.

	public static boolean controlling(Entity entity) {
		return !BY_PLAYER.isEmpty() && entity instanceof ServerPlayer player && of(player) != null;
	}

	public static boolean controlled(Entity entity) {
		return !BY_MOB.isEmpty() && entity instanceof Mob mob && !mob.level().isClientSide() && of(mob) != null;
	}

	public static boolean dreamed(@Nullable Entity entity) {
		if (BY_MOB.isEmpty() || !(entity instanceof Mob mob) || mob.level().isClientSide()) return false;
		Control control = of(mob);
		return control != null && control.dream;
	}

	public static boolean made(Entity entity) {
		return !BY_MOB.isEmpty() && entity instanceof Mob mob && !mob.level().isClientSide() && of(mob) instanceof Control control && control.made;
	}

	/** What the hearts of a player with this many of their own are to say. */
	public static float hearts(ServerPlayer player, float own) {
		return of(player) instanceof Control control ? control.hearts() : own;
	}

	/** A controlling player is sent to nobody, and their mob to everybody but them, unless their game knows it is them. */
	public static boolean hidden(Entity entity, ServerPlayer from) {
		if (BY_PLAYER.isEmpty()) return false;
		if (controlling(entity)) return entity != from;
		return entity instanceof Mob mob && of(mob) instanceof Control control && control.player == from && !control.seesItself;
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Controls::tick);
		// Before the player is saved.
		ServerPlayerEvents.LEAVE.register(player -> {
			Control control = of(player);
			if (control != null) end(control, Ending.LEAVING);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Control control : List.copyOf(BY_PLAYER.values())) end(control, Ending.LEAVING);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BY_PLAYER.clear();
			BY_MOB.clear();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Controls::allowDamage);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof Mob mob) || !(of(mob) instanceof Control control) || dies(control));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> controlled(entity) ? InteractionResult.FAIL : InteractionResult.PASS);
		PandoricalApi.visits().register(new VisitApi.Keeper() {
			@Override
			public Identifier id() {
				return Main.id("controlling");
			}

			/** A dreamer is the dream's to hold. */
			@Override
			public boolean holds(ServerPlayer player) {
				return of(player) instanceof Control control && !control.dream;
			}

			@Override
			public boolean leave(ServerPlayer player, VisitApi.Reason why) {
				if (of(player) instanceof Control control) end(control, Ending.STOPPED);
				return true;
			}
		});
	}

	static boolean start(ServerPlayer player, Mob mob, int ticks) {
		return start(player, mob, ticks, false, false, null);
	}

	/** As a mob made for it. */
	static boolean startMade(ServerPlayer player, Mob mob, int ticks) {
		return start(player, mob, ticks, false, true, null);
	}

	static boolean dream(ServerPlayer player, Mob mob, int ticks, @Nullable BlockPos bed) {
		return start(player, mob, ticks, true, true, bed);
	}

	private static boolean start(ServerPlayer player, Mob mob, int ticks, boolean dream, boolean made, @Nullable BlockPos bed) {
		if (of(player) != null || of(mob) != null) return false;
		ServerLevel level = (ServerLevel) mob.level();
		if (player.containerMenu != player.inventoryMenu) player.closeContainer();
		player.stopUsingItem();
		player.stopFallFlying();
		player.stopRiding();
		mob.stopRiding();

		Home home = Home.of(player);
		Body body = new Body(player, bed);
		if (!player.level().addFreshEntity(body)) return false;
		Seat seat = new Seat(level, player);
		seat.follow(mob);
		if (!level.addFreshEntity(seat)) {
			drop(body);
			return false;
		}
		Control control = new Control(player, mob, body, seat, ticks, dream, made);
		body.fall();
		player.setAttached(Away.BODY, home);
		BY_PLAYER.put(player.getUUID(), control);
		BY_MOB.put(mob.getUUID(), control);
		PandoricalApi.disguises().inhabit(player, mob);
		control.shape();
		if (player.level() != level) {
			player.teleportTo(level, mob.getX(), mob.getY(), mob.getZ(), Set.of(), mob.getYRot(), mob.getXRot(), true);
		}
		player.forceSetRotation(mob.getYRot(), false, mob.getXRot(), false);
		if (!player.startRiding(seat, true, false)) {
			end(control, Ending.STOPPED);
			return false;
		}
		if (control.cherished) mob.setAttached(Away.FROM, Away.of(mob));
		rouse(mob);
		for (Entity entity : List.of(player, mob, seat)) retrack(entity);
		control.show();
		return true;
	}

	/** Up, and with nothing on its mind. */
	private static void rouse(Mob mob) {
		if (mob.isSleeping()) mob.stopSleeping();
		if (mob instanceof Fox fox) ((FoxAccess) fox).polymorph$clearStates();
		if (mob instanceof TamableAnimal pet) {
			pet.setOrderedToSit(false);
			pet.setInSittingPose(false);
		}
		if (mob instanceof Camel camel) camel.standUpInstantly();
		// Whoever is trading with it is shown out.
		if (mob instanceof AbstractVillager trader) trader.setTradingPlayer(null);
		mob.setTarget(null);
		mob.getNavigation().stop();
		Mighty.rouse(mob);
	}

	private static void tick(MinecraftServer server) {
		if (BY_PLAYER.isEmpty()) return;
		for (Control control : List.copyOf(BY_PLAYER.values())) {
			if (of(control.player) != control) continue;
			ServerPlayer player = control.player;
			Mob mob = control.mob;
			if (mob.isRemoved() || !mob.isAlive()) {
				end(control, Ending.MOB_DIED);
				continue;
			}
			if (player.getVehicle() != control.seat) {
				boolean elsewhere = player.level() != mob.level() || player.distanceToSqr(control.seat) > ELSEWHERE * ELSEWHERE;
				end(control, elsewhere ? Ending.MOVED : Ending.STOPPED);
				continue;
			}
			if (control.body.isRemoved()) {
				end(control, Ending.STOPPED);
				continue;
			}
			control.sneaking = player.isShiftKeyDown() ? control.sneaking + 1 : 0;
			if (control.sneaking >= SNEAK_TO_STOP) {
				end(control, Ending.STOPPED);
				continue;
			}
			if (--control.left <= 0) {
				end(control, Ending.OVER);
				continue;
			}
			control.follow();
			if (control.left % 20 == 0) {
				((ServerLevel) control.body.level()).getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, control.body.chunkPosition(), 2);
			}
		}
	}

	/** The one way out, whatever the cause. Safe to call from inside anything's tick. */
	static void end(Control control, Ending why) {
		if (!BY_PLAYER.remove(control.player.getUUID(), control)) return;
		BY_MOB.remove(control.mob.getUUID(), control);
		ServerPlayer player = control.player;
		Mob mob = control.mob;

		player.stopRiding();
		control.seat.discard();
		control.unshow();
		if (!mob.isRemoved()) {
			Moves.settle(control);
			// First, or one still where its player lay down is in the way of their coming back there.
			if (control.made) vanish(mob);
		}
		Home home = player.removeAttached(Away.BODY);
		boolean gone = control.body.isRemoved();
		drop(control.body);
		if (why != Ending.MOVED) {
			if (gone) home.lead(player);
			else control.body.spot().setDown(player, (ServerLevel) control.body.level());
		}
		PandoricalApi.disguises().inhabit(player, null);
		retrack(player);

		if (!mob.isRemoved()) {
			if (control.cherished) Away.sendHome(mob);
			retrack(mob);
		}
		if (control.dream) {
			PolymorphDream.over(control);
			// Woken by Pandorical, it knows; any other ending is told to it.
			if (why != Ending.WOKEN) PandoricalApi.dreams().wake(player, switch (why) {
				case MOB_DIED -> DreamApi.Waking.DIED;
				case OVER -> DreamApi.Waking.WORLD_ENDED;
				case STOPPED -> DreamApi.Waking.PLAYER;
				case BODY_HURT, MOVED, LEAVING, WOKEN -> DreamApi.Waking.LEFT;
			});
		}
	}

	private static void drop(Body body) {
		if (body.isSleeping()) body.stopSleeping();
		body.discard();
	}

	private static void vanish(Mob mob) {
		((ServerLevel) mob.level()).sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 15,
			mob.getBbWidth() / 2, mob.getBbHeight() / 4, mob.getBbWidth() / 2, 0.02);
		mob.discard();
	}

	static void bodyHurt(ServerPlayer player, Body body, ServerLevel level, DamageSource source, float amount) {
		Control control = of(player);
		if (control == null || control.body != body) {
			body.discard();
			return;
		}
		int fire = body.getRemainingFireTicks();
		end(control, Ending.BODY_HURT);
		// A body cleared away by command is no reason to kill whose it is.
		if (source.is(DamageTypes.GENERIC_KILL)) return;
		player.setRemainingFireTicks(Math.max(fire, player.getRemainingFireTicks()));
		player.hurtServer(player.level(), source, amount);
	}

	private static boolean allowDamage(net.minecraft.world.entity.LivingEntity entity, DamageSource source, float amount) {
		if (BY_PLAYER.isEmpty()) return true;
		if (dreamed(source.getEntity()) || dreamed(source.getDirectEntity())) return false;
		if (entity instanceof ServerPlayer player && of(player) instanceof Control control) {
			if (!source.is(DamageTypes.GENERIC_KILL)) return false;
			end(control, Ending.STOPPED);
			return true;
		}
		if (entity instanceof Mob mob && of(mob) instanceof Control control) {
			control.player.connection.send(new ClientboundHurtAnimationPacket(control.player.getId(), 0));
		}
		return true;
	}

	/** Whether the mob dies of it. A cherished one does not, and one made for them is only gone. */
	private static boolean dies(Control control) {
		if (!control.cherished && !control.made) return true;
		control.mob.setHealth(1F);
		end(control, Ending.MOB_DIED);
		return false;
	}

	/** Has the tracker ask {@link #hidden} again of everybody near: it asks by itself only as somebody crosses into another section. */
	private static void retrack(Entity entity) {
		if (!(entity.level() instanceof ServerLevel level)) return;
		Object tracked = ((ChunkMapAccess) level.getChunkSource().chunkMap).polymorph$entityMap().get(entity.getId());
		if (tracked != null) ((TrackedEntityAccess) tracked).polymorph$updatePlayers(level.players());
	}

	/** For the packets: whether what this player just did is the mob's doing instead. */
	public static boolean took(ServerPlayer player, Click click) {
		Control control = of(player);
		if (control == null) return false;
		switch (click) {
			case LEFT -> Moves.attack(control);
			case RIGHT -> Moves.move(control);
			case INVENTORY -> {
				player.inventoryMenu.sendAllDataToRemote();
				control.showHotbar();
			}
			case NOTHING -> {}
		}
		return true;
	}

	public static void turnedTo(ServerPlayer player) {
		Control control = of(player);
		if (control != null) control.showHotbar();
	}

	public enum Click { LEFT, RIGHT, INVENTORY, NOTHING }
}
