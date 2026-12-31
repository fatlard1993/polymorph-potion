package justfatlard.polymorph_potion;

import justfatlard.polymorph_potion.mixin.DisplayAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/** What a controlling player rides: an empty display kept where it puts their eyes at the mob's, sent to nobody else. */
class Seat extends Display.BlockDisplay {
	static final String TAG = "polymorph_potion_seat";
	/** From a rider's feet to where they sit, and to their eyes, at a player's own size. */
	private static final double SITS = 0.6, EYES = 1.62;
	/** Off the floor by a hair, or rounding can put their feet in the block below the mob's. */
	private static final double LIFT = 0.01;
	static final double SMALLEST = 0.0625, LARGEST = 16;

	private final ServerPlayer rider;

	Seat(ServerLevel level, ServerPlayer rider) {
		super(EntityTypes.BLOCK_DISPLAY, level);
		this.rider = rider;
		addTag(TAG);
		((DisplayAccess) this).polymorph$setPosRotInterpolationDuration(2);
	}

	/** The size at which a player's eyes are as high as the mob's. */
	static double size(Mob mob) {
		return Math.clamp(mob.getEyeHeight() / EYES, SMALLEST, LARGEST);
	}

	void follow(Mob mob) {
		setPos(mob.getX(), mob.getEyeY() - (EYES - SITS) * size(mob) + LIFT, mob.getZ());
	}

	@Override
	public boolean broadcastToPlayer(ServerPlayer player) {
		return player == rider;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
