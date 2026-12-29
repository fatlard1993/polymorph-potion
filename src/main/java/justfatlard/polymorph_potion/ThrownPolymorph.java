package justfatlard.polymorph_potion;

import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** The potion in the air. A refusal gives it back; a splash with no mob in it is spent. */
public final class ThrownPolymorph extends ThrowableItemProjectile {
	private static final int COLOUR = 0xB04FE0;
	private static final double REACH = 4;

	public ThrownPolymorph(EntityType<? extends ThrownPolymorph> type, Level level) {
		super(type, level);
	}

	ThrownPolymorph(Level level, LivingEntity owner, ItemStack stack) {
		super(Main.THROWN, owner, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return Main.POTIONS.getFirst();
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel level) || isRemoved()) return;
		ServerPlayer thrower = getOwner() instanceof ServerPlayer player ? player : null;
		AABB burst = getBoundingBox().move(hit.getLocation().subtract(position()));
		Mob mob = struck(level, hit, burst, thrower);
		level.levelEvent(2002, blockPosition(), COLOUR);
		discard();
		if (mob == null) return;
		Component refusal = thrower == null ? Component.empty() : Refusals.of(thrower, mob);
		if (refusal == null && !splashed(burst, thrower)) refusal = Main.say("refused.dry", "You have to be in the splash too");
		if (refusal == null && Controls.start(thrower, mob, getItem().getItem() instanceof PolymorphPotionItem potion ? potion.ticks : Main.TICKS[0])) return;
		spawnAtLocation(level, getItem().copy());
		if (thrower != null) thrower.sendOverlayMessage(refusal != null ? refusal : Main.say("cannot", "Nothing happens"));
	}

	/** As far as the game's own splash potions reach. */
	private static boolean splashed(AABB burst, Entity one) {
		return burst.inflate(REACH, REACH / 2, REACH).intersects(one.getBoundingBox()) && burst.distanceToSqr(one.getBoundingBox()) < REACH * REACH;
	}

	/** Whoever it hit, or else the nearest in the splash, one that may be had before one that may not. */
	private static @Nullable Mob struck(ServerLevel level, HitResult hit, AABB burst, @Nullable ServerPlayer thrower) {
		if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof Mob mob) return mob;
		return level.getEntitiesOfClass(Mob.class, burst.inflate(REACH), mob -> mob.isAlive() && splashed(burst, mob)).stream()
			.min(Comparator.comparing((Mob mob) -> thrower != null && Refusals.of(thrower, mob) != null)
				.thenComparingDouble(mob -> burst.distanceToSqr(mob.getBoundingBox()))).orElse(null);
	}
}
