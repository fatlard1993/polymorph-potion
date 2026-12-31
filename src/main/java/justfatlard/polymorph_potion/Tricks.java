package justfatlard.polymorph_potion;

import justfatlard.polymorph_potion.mixin.BeeAccess;
import justfatlard.polymorph_potion.mixin.PufferfishAccess;
import justfatlard.polymorph_potion.mixin.RavagerAccess;
import justfatlard.polymorph_potion.mixin.SquidAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The moves {@link AnimalMoves} names, one to a kind. Each is false when it cannot be done now. */
final class Tricks {
	private Tricks() {}

	/** What a bee does for crops on one load of nectar. */
	private static final int CROPS_A_LOAD = 10;
	private static final double TONGUE = 5;

	/** Lasts until they go somewhere, though not for the first ticks, in which they may still be on their way. */
	private abstract static class Posing implements AnimalMoves.Lasting {
		private final Control control;
		int ticks;

		Posing(Control control) {
			this.control = control;
		}

		@Override
		public boolean tick() {
			Input keys = control.player.getLastClientInput();
			return ++ticks <= 10 || !(keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump());
		}

		@Override
		public boolean still() {
			return true;
		}
	}

	static boolean roll(Control control, Armadillo armadillo) {
		if (!armadillo.canStayRolledUp()) return false;
		armadillo.rollUp();
		control.doing = rolled(control, armadillo);
		return true;
	}

	/** Also for one that a blow made roll up, which only its own thinking would have had out again. */
	static AnimalMoves.Lasting rolled(Control control, Armadillo armadillo) {
		return new Posing(control) {
			@Override
			public boolean tick() {
				if (armadillo.shouldSwitchToScaredState()) armadillo.switchToState(Armadillo.ArmadilloState.SCARED);
				return super.tick() && armadillo.isScared() && armadillo.canStayRolledUp();
			}

			@Override
			public void stop() {
				armadillo.rollOut();
			}
		};
	}

	static boolean playDead(Control control, Axolotl axolotl) {
		if (!axolotl.isInWater()) return false;
		axolotl.setPlayingDead(true);
		control.doing = new Posing(control) {
			@Override
			public boolean tick() {
				boolean on = super.tick() && ticks <= 200 && axolotl.isInWater();
				if (ticks % 50 == 0) axolotl.heal(1F);
				return on;
			}

			@Override
			public void stop() {
				axolotl.setPlayingDead(false);
			}
		};
		return true;
	}

	/** From whatever is solid within three blocks over it. */
	static boolean hang(Control control, Bat bat) {
		BlockPos over = bat.blockPosition().above();
		for (int up = 0; up < 3 && bat.level().isEmptyBlock(over); up++) over = over.above();
		if (!bat.level().getBlockState(over).isRedstoneConductor(bat.level(), over)) return false;
		bat.setPos(bat.getX(), over.getY() - bat.getBbHeight(), bat.getZ());
		bat.setResting(true);
		control.doing = new Posing(control) {
			@Override
			public boolean tick() {
				return super.tick() && bat.isResting() && !bat.level().isEmptyBlock(bat.blockPosition().above());
			}

			@Override
			public void stop() {
				bat.setResting(false);
			}
		};
		return true;
	}

	static boolean ink(Control control, Squid squid) {
		if (!squid.isInWater()) return false;
		((SquidAccess) squid).polymorph$spawnInk();
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (++ticks > 12 || !squid.isInWater()) return false;
				squid.setDeltaMovement(control.player.getLookAngle().scale(0.6));
				return true;
			}
		};
		return true;
	}

	/** Its own spines do the rest, and it goes down again by itself. */
	static boolean puff(Control control, Pufferfish fish) {
		PufferfishAccess access = (PufferfishAccess) fish;
		access.polymorph$setInflateCounter(1);
		access.polymorph$setDeflateTimer(0);
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				return ++ticks < 120;
			}

			@Override
			public void stop() {
				access.polymorph$setInflateCounter(0);
			}
		};
		return true;
	}

	/** Pulls in whoever it catches, and swallows what frogs eat. */
	static boolean tongue(Control control, Frog frog) {
		ServerLevel level = (ServerLevel) frog.level();
		LivingEntity caught = control.dream ? null : Moves.lookedAt(control, TONGUE);
		frog.playSound(SoundEvents.FROG_TONGUE, 2F, 1F);
		frog.setPose(Pose.USING_TONGUE);
		if (caught != null) {
			frog.setTongueTarget(caught);
			Vec3 way = frog.position().subtract(caught.position());
			caught.setDeltaMovement(way.normalize().scale(Math.min(1.2, 0.2 + way.length() * 0.2)).add(0, 0.2, 0));
			caught.syncVelocity = true;
		}
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;

			@Override
			public boolean tick() {
				if (++ticks == 6 && caught != null && caught.isAlive() && Frog.canEat(caught)) {
					frog.playSound(SoundEvents.FROG_EAT, 2F, 1F);
					frog.doHurtTarget(level, caught);
					if (!caught.isAlive()) caught.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
				}
				return ticks < 10;
			}

			@Override
			public void stop() {
				frog.eraseTongueTarget();
				frog.setPose(Pose.STANDING);
			}
		};
		return true;
	}

	/** Nectar from a flower first, and then a growth to each crop under it until the nectar is spent. */
	static boolean pollinate(Control control, Bee bee) {
		ServerLevel level = (ServerLevel) bee.level();
		BlockPos at = bee.blockPosition();
		BeeAccess access = (BeeAccess) bee;
		if (!bee.hasNectar()) {
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 1, 2))) {
				if (!level.getBlockState(pos).is(BlockTags.BEE_ATTRACTIVE)) continue;
				access.polymorph$setHasNectar(true);
				bee.playSound(SoundEvents.BEE_POLLINATE, 1F, 1F);
				control.showHotbar();
				return true;
			}
			return false;
		}
		boolean grew = false;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -3, -1), at.offset(1, 0, 1))) {
			if (!grow(level, pos, bee)) continue;
			grew = true;
			level.levelEvent(2011, pos, 15);
			access.polymorph$grewCrop();
			if (access.polymorph$cropsGrown() < CROPS_A_LOAD) continue;
			bee.dropOffNectar();
			control.showHotbar();
			break;
		}
		return grew;
	}

	private static boolean grow(ServerLevel level, BlockPos pos, Bee bee) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(BlockTags.BEE_GROWABLES)) return false;
		BlockState grown = grown(state);
		if (grown != null) return level.setBlockAndUpdate(pos, grown);
		if (state.getBlock() instanceof CropBlock || state.getBlock() instanceof StemBlock || state.getBlock() instanceof SweetBerryBushBlock) return false;
		if (!(state.getBlock() instanceof BonemealableBlock plant) || !plant.isValidBonemealTarget(level, pos, state, BonemealSource.MOB)) return false;
		plant.performBonemeal(level, bee.getRandom(), pos, state, BonemealSource.MOB);
		return true;
	}

	/** One stage on, or null for what is ripe or has no stages. */
	private static @Nullable BlockState grown(BlockState state) {
		return switch (state.getBlock()) {
			case CropBlock crop when !crop.isMaxAge(state) -> crop.getStateForAge(crop.getAge(state) + 1);
			case StemBlock stem when state.getValue(StemBlock.AGE) < StemBlock.MAX_AGE -> state.cycle(StemBlock.AGE);
			case SweetBerryBushBlock bush when state.getValue(SweetBerryBushBlock.AGE) < SweetBerryBushBlock.MAX_AGE -> state.cycle(SweetBerryBushBlock.AGE);
			default -> null;
		};
	}

	/** Out of the water and back, and whoever swims near is quick for a while, as they are by one of its own accord. */
	static boolean breach(Control control, Dolphin dolphin) {
		if (!dolphin.isInWater()) return false;
		Vec3 ahead = Vec3.directionFromRotation(0F, control.player.getYRot());
		dolphin.setDeltaMovement(ahead.x * 0.7, 0.9, ahead.z * 0.7);
		dolphin.needsSync = true;
		dolphin.playSound(SoundEvents.DOLPHIN_JUMP, 1F, 1F);
		if (!control.dream) {
			for (ServerPlayer near : ((ServerLevel) dolphin.level()).getPlayers(one -> one != control.player && one.isInWater() && one.distanceToSqr(dolphin) < 100)) {
				near.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 100), dolphin);
			}
		}
		control.doing = new AnimalMoves.Lasting() {
			private int ticks;
			private boolean out;

			@Override
			public boolean tick() {
				out |= !dolphin.isInWater();
				return ++ticks < (out ? 60 : 15) && !(out && (dolphin.isInWater() || dolphin.onGround()));
			}

			@Override
			public boolean loose() {
				return true;
			}
		};
		return true;
	}

	/** The game's own try is a toss of a coin, and says the same for a lost one as for nobody to copy. */
	static boolean imitate(Parrot parrot) {
		for (int tries = 0; tries < 16; tries++) {
			if (Parrot.imitateNearbyMobs(parrot.level(), parrot)) return true;
		}
		return false;
	}

	static boolean roar(Control control, Ravager ravager) {
		if (control.dream) return false;
		ravager.playSound(SoundEvents.RAVAGER_ROAR, 1F, 1F);
		((RavagerAccess) ravager).polymorph$setRoarTick(20);
		return true;
	}
}
