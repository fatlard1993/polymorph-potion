package justfatlard.polymorph_potion;

import java.util.Set;
import justfatlard.polymorph_potion.mixin.MobAccess;
import justfatlard.polymorph_potion.mixin.WitherAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.BreezeWindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Those who fight by more than goals, or choose for themselves who is worth it. */
final class Mighty {
	private Mighty() {}

	private static final Set<String> DIVERS = Set.of("gilded_dragon");
	private static final double NEAR = 24, AHEAD = 8;
	/** Ticks a dragon has to come near enough and breathe. */
	private static final int BREATH = 160;
	private static final byte WARDEN_CHARGES = 62;
	private static final int BOOM_CHARGE = 34;
	private static final double BOOM = 15;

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
		return DIVERS.contains(EntityType.getKey(dragon.getType()).getPath());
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

	static boolean windCharge(Control control, Breeze breeze) {
		ServerLevel level = (ServerLevel) breeze.level();
		Vec3 way = Moves.aim(control).getBoundingBox().getCenter().subtract(breeze.getX(), breeze.getFiringYPosition(), breeze.getZ());
		Projectile.spawnProjectileUsingShoot(new BreezeWindCharge(breeze, level), level, ItemStack.EMPTY, way.x, way.y, way.z, 0.7F, 1F);
		breeze.playSound(SoundEvents.BREEZE_SHOOT, 1.5F, 1F);
		return true;
	}

	/** The game's own, wind up and all, but for the warden having to be angry first. */
	static boolean boom(Control control, Warden warden) {
		ServerLevel level = (ServerLevel) warden.level();
		level.broadcastEntityEvent(warden, WARDEN_CHARGES);
		warden.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3F, 1F);
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (++ticks < BOOM_CHARGE) return true;
				Vec3 chest = warden.position().add(warden.getAttachments().get(EntityAttachment.WARDEN_CHEST, 0, warden.getYRot()));
				LivingEntity struck = Moves.lookedAt(control, BOOM);
				Vec3 way = (struck != null ? struck.getEyePosition() : warden.getEyePosition().add(control.player.getLookAngle().scale(BOOM))).subtract(chest);
				Vec3 step = way.normalize();
				for (int i = 1; i < way.length() + 7; i++) {
					Vec3 at = chest.add(step.scale(i));
					level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
				}
				warden.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3F, 1F);
				if (struck != null && struck.hurtServer(level, level.damageSources().sonicBoom(warden), 10F)) {
					double stands = 1 - struck.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
					struck.push(step.x * 2.5 * stands, step.y * 0.5 * stands, step.z * 2.5 * stands);
				}
				return false;
			}

			@Override
			public boolean still() {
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
