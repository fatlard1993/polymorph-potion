package justfatlard.polymorph_potion;

import justfatlard.polymorph_potion.mixin.MobAccess;
import justfatlard.polymorph_potion.mixin.ShulkerAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a controlled mob does at a click: its ordinary blow on the left, and on the right the thing only it can do. */
final class Moves {
	private Moves() {}

	private static final int BETWEEN_BLOWS = 20, BETWEEN_SHOTS = 30, BETWEEN_MOVES = 40;
	/** How long its own goals run at what it was pointed at: a ghast takes a second to charge, a guardian four and a half. */
	private static final int ACTS_FOR = 100;
	private static final double SIGHT = 32;

	static Component name(Control control) {
		if (control.mob instanceof Creeper) return Main.say("move.fuse", "Light Fuse");
		if (control.mob instanceof Enderman) return Main.say("move.teleport", "Teleport");
		Component animals = AnimalMoves.name(control);
		if (animals != null) return animals;
		return fights(control.mob) && !control.dream ? Main.say("move.own", "Special Attack") : Main.say("move.voice", "Make Noise");
	}

	private static boolean fights(Mob mob) {
		return mob instanceof RangedAttackMob || mob instanceof Ghast || mob instanceof Shulker || mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE);
	}

	static void attack(Control control) {
		if (control.attackWait > 0) return;
		Mob mob = control.mob;
		ServerLevel level = (ServerLevel) mob.level();
		control.attackWait = BETWEEN_BLOWS;
		if (!control.dream && mob instanceof RangedAttackMob shooter && shoots(mob)) {
			control.attackWait = BETWEEN_SHOTS;
			mob.swingForAttack(InteractionHand.MAIN_HAND);
			shooter.performRangedAttack(aim(control), 1F);
			return;
		}
		mob.swingForAttack(InteractionHand.MAIN_HAND);
		LivingEntity struck = control.dream || !mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? null
			: lookedAt(control, reach(mob));
		if (struck == null && mob instanceof Enderman enderman && Carrying.takeOrPut(control, enderman)) return;
		if (struck == null || !mob.doHurtTarget(level, struck)) mob.playAmbientSound();
	}

	/** Whether what it holds, or what it is, lets it shoot at once. A crossbow has to be wound, which its own goals do. */
	private static boolean shoots(Mob mob) {
		if (mob instanceof CrossbowAttackMob) return false;
		if (mob instanceof AbstractSkeleton) return mob.getMainHandItem().getItem() instanceof BowItem;
		return !(mob instanceof Drowned) || mob.getMainHandItem().is(Items.TRIDENT);
	}

	/** From its eyes, and one that stands tall can still hit what is at its feet. */
	private static double reach(Mob mob) {
		return mob.getBbWidth() / 2 + 2 + Math.max(0, mob.getEyeHeight() - 1.62);
	}

	static void move(Control control) {
		if (control.doing != null && control.doing.still()) {
			stopDoing(control);
			control.moveWait = BETWEEN_BLOWS;
			return;
		}
		if (control.moveWait > 0 || control.doing != null) return;
		control.moveWait = BETWEEN_MOVES;
		Mob mob = control.mob;
		ServerLevel level = (ServerLevel) mob.level();
		if (mob instanceof Creeper creeper) {
			if (control.dream) bang(control, level);
			else creeper.ignite();
		} else if (mob instanceof Enderman enderman) {
			Vec3 to = teleportTo(control);
			enderman.teleport(to.x, to.y, to.z);
		} else if (!AnimalMoves.move(control)) {
			mob.playAmbientSound();
			if (control.dream || !fights(mob) || AnimalMoves.name(control) != null) return;
			control.target = aim(control);
			control.acting = ACTS_FOR;
		}
	}

	/** All noise: nobody is hurt and nothing broken, and the dreamer wakes. */
	private static void bang(Control control, ServerLevel level) {
		Mob mob = control.mob;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, mob.getX(), mob.getY(0.5), mob.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 4F, 1F);
		Controls.end(control, Controls.Ending.MOB_DIED);
	}

	private static Vec3 teleportTo(Control control) {
		HitResult hit = look(control, SIGHT);
		if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
			return Vec3.atBottomCenterOf(block.getBlockPos().relative(block.getDirection()));
		}
		return hit.getLocation();
	}

	/** Runs down the waits; true while its own goals are to run, kept pointed at what it was pointed at. */
	static boolean tick(Control control) {
		if (control.attackWait > 0) control.attackWait--;
		if (control.moveWait > 0) control.moveWait--;
		if (control.eggWait > 0) control.eggWait--;
		if (control.doing == null && control.mob instanceof Armadillo armadillo && armadillo.isScared()) control.doing = Tricks.rolled(control, armadillo);
		if (control.doing != null && !control.doing.tick()) stopDoing(control);
		if (control.acting <= 0) return false;
		if (--control.acting == 0 || control.target == null || !control.target.isAlive()) {
			settle(control);
			return false;
		}
		if (control.target instanceof Aim) control.target = aim(control);
		control.mob.setTarget(control.target);
		if (!control.mob.getBrain().isBrainDead()) control.mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, control.target);
		return true;
	}

	private static void stopDoing(Control control) {
		if (control.doing == null) return;
		control.doing.stop();
		control.doing = null;
	}

	/** Nothing on its mind, and nothing half done. */
	static void settle(Control control) {
		Mob mob = control.mob;
		control.acting = 0;
		control.target = null;
		stopDoing(control);
		mob.setTarget(null);
		mob.setAggressive(false);
		if (!mob.getBrain().isBrainDead()) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		((MobAccess) mob).polymorph$goals().getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
		mob.getNavigation().stop();
	}

	/** Who its controller looks at, or the place where nobody is. */
	static LivingEntity aim(Control control) {
		LivingEntity seen = lookedAt(control, SIGHT);
		if (seen != null) return seen;
		Vec3 eyes = control.mob.getEyePosition();
		Vec3 hit = look(control, SIGHT).getLocation();
		// A little short of a wall, so that it can be seen.
		return new Aim((ServerLevel) control.mob.level(), hit.subtract(hit.subtract(eyes).normalize().scale(0.3)));
	}

	private static BlockHitResult look(Control control, double far) {
		Vec3 eyes = control.mob.getEyePosition();
		return control.mob.level().clip(new ClipContext(eyes, eyes.add(control.player.getLookAngle().scale(far)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, control.mob));
	}

	static @Nullable LivingEntity lookedAt(Control control, double far) {
		Mob mob = control.mob;
		Vec3 eyes = mob.getEyePosition();
		Vec3 to = look(control, far).getLocation();
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(mob, eyes, to, new AABB(eyes, to).inflate(1),
			(Entity one) -> one instanceof LivingEntity && one != control.player && one.isPickable() && one.isAlive(), eyes.distanceToSqr(to) + 1);
		return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
	}
}
