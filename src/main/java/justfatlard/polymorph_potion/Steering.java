package justfatlard.polymorph_potion;

import justfatlard.polymorph_potion.mixin.CubeMoveControlAccess;
import justfatlard.polymorph_potion.mixin.MobAccess;
import justfatlard.polymorph_potion.mixin.ShulkerAccess;
import justfatlard.polymorph_potion.mixin.SquidAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * A controlled mob's thinking, in place of its own: the keys say where it wants to go, and its own
 * movement takes it there, so a slime hops and a ghast drifts. One whose movement takes no telling
 * is pushed along at its own pace.
 */
public final class Steering {
	private Steering() {}

	private static final double SPRINT = 1.35;
	private static final int STUCK = 10;
	/** A speed below this is one the game makes up for elsewhere: a camel's is meant for a rider. */
	private static final double SLOWEST = 0.2;
	/** What swims by its own movement and walks only along a path. */
	private static final float ASHORE = 0.2F;

	/** False for a mob nobody controls, to think for itself. */
	public static boolean steer(Mob mob) {
		Control control = Controls.of(mob);
		if (control == null) return false;
		MobAccess access = (MobAccess) mob;
		ServerLevel level = (ServerLevel) mob.level();
		Input keys = control.player.getLastClientInput();
		boolean swims = mob.isInWater() && (mob instanceof Squid || mob.getNavigation() instanceof WaterBoundPathNavigation
			|| mob.getNavigation() instanceof AmphibiousPathNavigation);
		boolean flies = mob.isNoGravity() || mob instanceof Bat || mob instanceof Phantom || mob.getNavigation() instanceof FlyingPathNavigation
			|| mob.getMoveControl() instanceof Ghast.GhastMoveControl;
		Vec3 way = way(control, keys, swims || flies);
		double pace = (keys.sprint() ? SPRINT : 1) * quicker(mob);

		mob.setNoActionTime(0);
		mob.getSensing().tick();
		boolean acting = Moves.tick(control);
		boolean still = control.doing != null && control.doing.still(), loose = control.doing != null && control.doing.loose();
		if (still) {
			way = Vec3.ZERO;
			keys = Input.EMPTY;
		}
		if (acting) access.polymorph$goals().tick();
		mob.getNavigation().stop();

		boolean mighty = Mighty.minds(mob);
		if (mighty) Mighty.tick(mob);
		boolean pushed = Neighbours.wildDragon(mob) || mob instanceof Bat || mob instanceof Phantom || swims || flies && slow(control, way);
		tell(mob, way, pace, flies);
		// Its brain is in there, and an enderman's daylight nerves; a rabbit's hop is too, and a blaze's rise.
		if (!(mighty || mob instanceof Bat || mob instanceof Enderman) && (acting || mob.getBrain().isBrainDead())) {
			access.polymorph$customServerAiStep(level);
			mob.getNavigation().stop();
			tell(mob, way, pace, flies);
		}
		if (mob instanceof Squid squid) {
			((SquidAccess) squid).polymorph$setMovementVector(way.scale(0.2 * pace));
		} else if (pushed && !loose && !(still && mob instanceof Bat)) {
			push(mob, way, pace);
		} else if (!swims && walksByPath(mob)) {
			mob.setSpeed(way.lengthSqr() < 1.0E-4 ? 0F : (float) (ASHORE * pace));
		} else {
			mob.getMoveControl().tick();
		}
		jump(control, keys);
		mob.getJumpControl().tick();
		face(control, way);
		return true;
	}

	/** Which way the keys say, a unit long, or nothing. Up and down with the look for what flies or swims. */
	private static Vec3 way(Control control, Input keys, boolean free) {
		int ahead = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
		int aside = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
		float yaw = control.player.getYRot();
		Vec3 way = Vec3.directionFromRotation(free ? control.player.getXRot() : 0F, yaw).scale(ahead)
			.add(Vec3.directionFromRotation(0F, yaw - 90F).scale(aside));
		if (free && keys.jump()) way = way.add(0, 1, 0);
		return way.normalize();
	}

	private static void tell(Mob mob, Vec3 way, double pace, boolean flies) {
		boolean still = way.lengthSqr() < 1.0E-4;
		if (mob.getMoveControl() instanceof CubeMoveControlAccess cube) {
			if (still) return;
			cube.polymorph$setDirection(yaw(way), false);
			cube.polymorph$setWantedMovement(pace);
			return;
		}
		// Told to go where it is, it stops, whatever a goal of its own has just asked for.
		Vec3 to = still ? mob.position() : mob.position().add(way.scale(flies ? 4 : 2));
		mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, pace);
	}

	private static double quicker(Mob mob) {
		if (!mob.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED)) return 1;
		double speed = mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
		return speed > 0 && speed < SLOWEST && !mob.isNoGravity() && !mob.isInWater() ? SLOWEST / speed : 1;
	}

	private static boolean walksByPath(Mob mob) {
		return mob instanceof Turtle || mob.getMoveControl() instanceof SmoothSwimmingMoveControl && mob.getNavigation() instanceof AmphibiousPathNavigation;
	}

	private static boolean slow(Control control, Vec3 way) {
		boolean told = way.lengthSqr() > 0.5;
		boolean going = control.mob.getDeltaMovement().dot(way) > 0.02;
		control.stuck = !told ? 0 : going && control.stuck < STUCK ? 0 : Math.min(control.stuck + 1, STUCK);
		return control.stuck >= STUCK;
	}

	private static void push(Mob mob, Vec3 way, double pace) {
		double speed = Neighbours.wildDragon(mob) ? 0.45 : switch (mob) {
			case Phantom phantom -> 0.45;
			case Bat bat -> 0.25;
			default -> Math.clamp(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.2, 0.08, 0.3);
		};
		if (mob instanceof Bat bat) bat.setResting(false);
		mob.setZza(0F);
		mob.setSpeed(0F);
		mob.setDeltaMovement(mob.getDeltaMovement().lerp(way.scale(speed * pace), 0.3));
	}

	private static void jump(Control control, Input keys) {
		Mob mob = control.mob;
		if (mob instanceof Shulker shulker) {
			if (keys.jump() && !control.jumped) ((ShulkerAccess) shulker).polymorph$teleportSomewhere();
		} else if (keys.jump() && !(mob.getMoveControl() instanceof CubeMoveControlAccess) && (mob.onGround() || mob.isInLiquid())) {
			mob.getJumpControl().jump();
		}
		control.jumped = keys.jump();
	}

	/** Its head goes with the player's look; its body with the way it goes, or with its head when it stands. */
	private static void face(Control control, Vec3 way) {
		Mob mob = control.mob;
		float yaw = control.player.getYRot();
		if (way.lengthSqr() < 1.0E-4) {
			if (!(mob.getMoveControl() instanceof CubeMoveControlAccess)) mob.setYRot(yaw);
		} else if (way.horizontalDistanceSqr() > 1.0E-4 && !(mob.getMoveControl() instanceof CubeMoveControlAccess)) {
			mob.setYRot(yaw(way));
		}
		mob.setYHeadRot(yaw);
		mob.setXRot(control.player.getXRot());
	}

	private static float yaw(Vec3 way) {
		return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90F;
	}
}
