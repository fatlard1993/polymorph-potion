package justfatlard.polymorph_potion;

import justfatlard.polymorph_potion.mixin.HorseAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a right click does for the kinds with something of their own to do besides fighting. */
final class AnimalMoves {
	private AnimalMoves() {}

	/** A move that takes a while. */
	interface Lasting {
		/** False once it is over. */
		boolean tick();

		/** However it ended, also halfway. */
		default void stop() {}

		/** Held where it is meanwhile. */
		default boolean still() {
			return false;
		}

		/** Going by its own momentum meanwhile, even one that is otherwise pushed along. */
		default boolean loose() {
			return false;
		}
	}

	private static final int BETWEEN_EGGS = 600, BETWEEN_DASHES = 60;
	/** Blocks a pounce goes for each block a tick it sets off with. */
	private static final double POUNCE_REACH = 6.45;
	private static final byte SHEEP_EATS = 10, GOAT_LOWERS_HEAD = 58, GOAT_RAISES_HEAD = 59;

	/** Null for a mob with none. */
	static @Nullable Component name(Control control) {
		return switch (control.mob) {
			case Chicken chicken when lays(control, chicken) -> Main.say("move.egg", "Lay Egg");
			case Sheep sheep -> Main.say("move.graze", "Eat Grass");
			case Fox fox -> Main.say("move.pounce", "Pounce");
			case Goat goat -> Main.say("move.ram", "Ram");
			case Llama llama -> null;
			case Camel camel -> Main.say("move.dash", "Dash");
			case AbstractHorse horse -> Main.say("move.leap", "Leap");
			case Armadillo armadillo -> Main.say("move.roll", "Roll Up");
			case Axolotl axolotl -> Main.say("move.play_dead", "Play Dead");
			case Bat bat -> Main.say("move.hang", "Hang");
			case Bee bee when !control.dream -> bee.hasNectar() ? Main.say("move.pollinate", "Pollinate") : Main.say("move.nectar", "Gather Nectar");
			case Dolphin dolphin -> Main.say("move.leap", "Leap");
			case Frog frog -> Main.say("move.tongue", "Tongue");
			case Parrot parrot -> Main.say("move.imitate", "Imitate");
			case Pufferfish fish -> Main.say("move.puff", "Puff Up");
			case Ravager ravager when !control.dream -> Main.say("move.roar", "Roar");
			case Squid squid -> Main.say("move.ink", "Squirt Ink");
			case Breeze breeze when !control.dream -> Main.say("move.wind", "Wind Charge");
			case Warden warden when !control.dream -> Main.say("move.boom", "Sonic Boom");
			case WitherBoss wither when !control.dream -> Main.say("move.blue_skull", "Blue Skull");
			case Mob dragon when !control.dream && Neighbours.wildDragon(dragon) -> Mighty.dives(dragon) ? Main.say("move.dive", "Dive") : Main.say("move.breath", "Breathe");
			default -> null;
		};
	}

	/** False when it has none, or cannot now. */
	static boolean move(Control control) {
		return switch (control.mob) {
			case Chicken chicken when lays(control, chicken) -> layEgg(control, chicken);
			case Sheep sheep -> graze(control, sheep);
			case Fox fox -> pounce(control, fox);
			case Goat goat -> ram(control, goat);
			case Llama llama -> false;
			case AbstractHorse horse -> leap(control, horse);
			case Armadillo armadillo -> Tricks.roll(control, armadillo);
			case Axolotl axolotl -> Tricks.playDead(control, axolotl);
			case Bat bat -> Tricks.hang(control, bat);
			case Bee bee when !control.dream -> Tricks.pollinate(control, bee);
			case Dolphin dolphin -> Tricks.breach(control, dolphin);
			case Frog frog -> Tricks.tongue(control, frog);
			case Parrot parrot -> Tricks.imitate(parrot);
			case Pufferfish fish -> Tricks.puff(control, fish);
			case Ravager ravager -> Tricks.roar(control, ravager);
			case Squid squid -> Tricks.ink(control, squid);
			case Breeze breeze when !control.dream -> Mighty.windCharge(control, breeze);
			case Warden warden when !control.dream -> Mighty.boom(control, warden);
			case WitherBoss wither when !control.dream -> Mighty.blueSkull(control, wither);
			case Mob dragon when !control.dream && Neighbours.wildDragon(dragon) -> Mighty.breathe(control, dragon);
			default -> false;
		};
	}

	/** Not in a dream, which leaves nothing behind. */
	private static boolean lays(Control control, Chicken chicken) {
		return !control.dream && !chicken.isBaby() && !chicken.isChickenJockey();
	}

	private static boolean layEgg(Control control, Chicken chicken) {
		if (control.eggWait > 0) return false;
		control.eggWait = BETWEEN_EGGS;
		chicken.eggTime = 1;
		return true;
	}

	private static boolean graze(Control control, Sheep sheep) {
		BlockPos at = sheep.blockPosition();
		if (!sheep.level().getBlockState(at).is(BlockTags.EDIBLE_FOR_SHEEP) && !sheep.level().getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) return false;
		if (control.dream) {
			sheep.level().broadcastEntityEvent(sheep, SHEEP_EATS);
			return true;
		}
		EatBlockGoal eating = new EatBlockGoal(sheep);
		eating.start();
		control.doing = new Lasting() {
			private boolean second;

			/** Every other tick, as goals are run, or it is over before its head is down. */
			@Override
			public boolean tick() {
				second = !second;
				if (second) eating.tick();
				return eating.canContinueToUse();
			}
		};
		return true;
	}

	/** The height of the game's own pounce, and as far as where its controller looks. */
	private static boolean pounce(Control control, Fox fox) {
		if (!fox.onGround()) return false;
		Vec3 way = Moves.aim(control).position().subtract(fox.position()).horizontal();
		double speed = Math.clamp(way.length() / POUNCE_REACH, 0.2, 1.2);
		way = way.lengthSqr() < 1.0E-4 ? ahead(control) : way.normalize();
		fox.setDeltaMovement(way.x * speed, 0.9, way.z * speed);
		fox.needsSync = true;
		fox.setIsPouncing(true);
		fox.playSound(SoundEvents.FOX_AGGRO, 1F, 1F);
		control.doing = new Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (++ticks > 2 && (fox.onGround() || fox.isInLiquid())) return strike();
				return fox.getDeltaMovement().y >= 0 || strike();
			}

			/** True to go on falling, with nobody under it yet. */
			private boolean strike() {
				LivingEntity under = touched(control);
				if (under != null && !control.dream) fox.doHurtTarget((ServerLevel) fox.level(), under);
				return under == null && !fox.onGround() && !fox.isInLiquid();
			}

			@Override
			public void stop() {
				fox.setIsPouncing(false);
			}
		};
		return true;
	}

	/** Head down for a second, then straight at whatever is in the way. */
	private static boolean ram(Control control, Goat goat) {
		ServerLevel level = (ServerLevel) goat.level();
		level.broadcastEntityEvent(goat, GOAT_LOWERS_HEAD);
		goat.playSound(goat.isScreamingGoat() ? SoundEvents.GOAT_SCREAMING_PREPARE_RAM : SoundEvents.GOAT_PREPARE_RAM, 1F, 1F);
		control.doing = new Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (++ticks <= 20) return true;
				Vec3 ahead = ahead(control);
				LivingEntity struck = touched(control);
				if (struck != null) {
					impact();
					if (!control.dream) knock(level, goat, struck, ahead);
					return false;
				}
				// Not in its first ticks, when what it touches is where it stood.
				if (ticks > 23 && goat.horizontalCollision) {
					BlockPos wall = BlockPos.containing(goat.position().add(ahead));
					if (level.getBlockState(wall).is(BlockTags.SNAPS_GOAT_HORN) || level.getBlockState(wall.above()).is(BlockTags.SNAPS_GOAT_HORN)) {
						impact();
						if (!control.dream && goat.dropHorn()) level.playSound(null, goat, SoundEvents.GOAT_HORN_BREAK, SoundSource.NEUTRAL, 1F, 1F);
					}
					return false;
				}
				goat.setDeltaMovement(ahead.x * 0.6, goat.getDeltaMovement().y, ahead.z * 0.6);
				return ticks < 50;
			}

			private void impact() {
				level.playSound(null, goat, goat.isScreamingGoat() ? SoundEvents.GOAT_SCREAMING_RAM_IMPACT : SoundEvents.GOAT_RAM_IMPACT, SoundSource.NEUTRAL, 1F, 1F);
			}

			@Override
			public void stop() {
				level.broadcastEntityEvent(goat, GOAT_RAISES_HEAD);
			}
		};
		return true;
	}

	private static void knock(ServerLevel level, Goat goat, LivingEntity struck, Vec3 ahead) {
		float damage = (float) goat.getAttributeValue(Attributes.ATTACK_DAMAGE);
		struck.hurtServer(level, level.damageSources().noAggroMobAttack(goat), damage);
		DamageSource source = level.damageSources().mobAttack(goat);
		struck.knockback(goat.isBaby() ? 1 : 2.5, -ahead.x, -ahead.z, source, damage);
	}

	private static boolean leap(Control control, AbstractHorse horse) {
		if (!horse.onGround()) return false;
		horse.setYRot(control.player.getYRot());
		((HorseAccess) horse).polymorph$leap(1F, new Vec3(0, 0, 1));
		if (horse instanceof Camel) control.moveWait = BETWEEN_DASHES;
		else {
			// What a rider's jump adds is for one at a gallop already.
			horse.addDeltaMovement(ahead(control).scale(0.6));
			horse.playSound(SoundEvents.HORSE_JUMP, 0.4F, 1F);
		}
		return true;
	}

	private static Vec3 ahead(Control control) {
		return Vec3.directionFromRotation(0F, control.player.getYRot());
	}

	/** Never its controller's own body, which it is easy to land on by mistake. */
	private static @Nullable LivingEntity touched(Control control) {
		Mob mob = control.mob;
		return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(0.4),
				one -> one != mob && one != control.player && one != control.body && one.isAlive() && one.isPickable())
			.stream().findFirst().orElse(null);
	}
}
