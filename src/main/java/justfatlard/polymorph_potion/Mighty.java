package justfatlard.polymorph_potion;

import java.util.Set;
import justfatlard.polymorph_potion.mixin.MobAccess;
import justfatlard.polymorph_potion.mixin.WitherAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;

/** The wither and the wild dragons, who fight by more than goals: left to it, they would go on at whoever is near. */
final class Mighty {
	private Mighty() {}

	private static final Set<String> DIVERS = Set.of("gilded_dragon");
	private static final double NEAR = 24, AHEAD = 8;
	/** Ticks a dragon has to come near enough and breathe. */
	private static final int BREATH = 160;

	/** Whether its own thinking is to be left out. A wither still gathering itself has nothing else on its mind. */
	static boolean minds(Mob mob) {
		return mob instanceof WitherBoss wither ? wither.getInvulnerableTicks() <= 0 : Neighbours.wildDragon(mob);
	}

	static void rouse(Mob mob) {
		if (mob instanceof WitherBoss wither) {
			for (int head = 0; head < 3; head++) wither.setAlternativeTarget(head, 0);
		} else if (Neighbours.wildDragon(mob)) {
			mob.noPhysics = false;
			calm(mob);
		}
	}

	static void tick(Mob mob) {
		if (mob instanceof WitherBoss wither) ((WitherAccess) wither).polymorph$bar().setProgress(wither.getHealth() / wither.getMaxHealth());
	}

	/** In the air, after nobody. One turn of her own thinking has everybody shown it, with a target that keeps her from looking for one. */
	private static void calm(Mob dragon) {
		ServerLevel level = (ServerLevel) dragon.level();
		Vec3 going = dragon.getDeltaMovement();
		Neighbours.setMood(dragon, "CIRCLING");
		dragon.setTarget(new Aim(level, dragon.position()));
		((MobAccess) dragon).polymorph$customServerAiStep(level);
		dragon.setTarget(null);
		dragon.setDeltaMovement(going);
	}

	static boolean dives(Mob dragon) {
		return DIVERS.contains(net.minecraft.world.entity.EntityType.getKey(dragon.getType()).getPath());
	}

	/** Hers from beginning to end: she comes near, hangs there, and breathes or dives. */
	static boolean breathe(Control control, Mob dragon) {
		ServerLevel level = (ServerLevel) dragon.level();
		LivingEntity seen = Moves.lookedAt(control, NEAR);
		Neighbours.setMood(dragon, dives(dragon) ? "SWOOPING" : "BREATHING");
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (seen != null && !seen.isAlive()) return false;
				dragon.setTarget(seen != null ? seen : new Aim(level, dragon.getEyePosition().add(control.player.getLookAngle().scale(AHEAD))));
				((MobAccess) dragon).polymorph$customServerAiStep(level);
				return ++ticks < BREATH && Neighbours.attacking(dragon);
			}

			@Override
			public void stop() {
				calm(dragon);
			}

			@Override
			public boolean loose() {
				return true;
			}
		};
		return true;
	}

	/** The slow blue one, which breaks what the black ones cannot. */
	static boolean blueSkull(Control control, WitherBoss wither) {
		Vec3 at = Moves.aim(control).getBoundingBox().getCenter();
		((WitherAccess) wither).polymorph$shoot(0, at.x, at.y, at.z, true);
		return true;
	}
}
