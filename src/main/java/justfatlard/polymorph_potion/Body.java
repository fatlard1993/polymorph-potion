package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.List;
import justfatlard.pandorical.api.BodyApi;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.polymorph_potion.mixin.InteractionAccess;
import justfatlard.polymorph_potion.mixin.MannequinAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A player's own body, left limp on the ground or in bed while they are a mob. What hurts it calls them back and is theirs to take. */
class Body extends Mannequin {
	/** Half the depth of a trunk: somebody lying down is drawn about the line down their middle. */
	private static final double LIFT = 0.13;
	private static final double LENGTH = 1.7, HALF_WIDTH = 0.25, HEIGHT = 0.4;

	private final ServerPlayer whose;
	private final float yaw, pitch;
	/** From the feet to the head; nought where there is no room to lie. Null in bed, and while the game is still building this. */
	private @Nullable Vec3 lies;
	private final List<Hold> holds = new ArrayList<>();

	Body(ServerPlayer player, @Nullable BlockPos bed) {
		super(EntityTypes.MANNEQUIN, player.level());
		whose = player;
		yaw = player.getYRot();
		pitch = player.getXRot();
		snapTo(player.getX(), player.getY(), player.getZ(), yaw, pitch);
		setYHeadRot(player.getYHeadRot());
		setYBodyRot(player.yBodyRot);
		((MannequinAccess) this).polymorph$setProfile(ResolvableProfile.createResolved(player.getGameProfile()));
		((MannequinAccess) this).polymorph$setHideDescription(true);
		setCustomName(player.getDisplayName());
		setMainArm(player.getMainArm());
		for (EquipmentSlot slot : EquipmentSlot.VALUES) setItemSlot(slot, player.getItemBySlot(slot).copy());
		setRemainingFireTicks(player.getRemainingFireTicks());
		setAirSupply(player.getAirSupply());
		if (bed != null) startSleeping(bed);
		else lieDown();
	}

	private void lieDown() {
		Vec3 feet = position().add(0, LIFT, 0);
		Vec3 way = room(feet);
		// The game draws a sleeper with no bed with their head to the west of their yaw.
		float turned = way.equals(Vec3.ZERO) ? yaw : (float) Math.toDegrees(Math.atan2(way.z, -way.x));
		setPose(Pose.SLEEPING);
		lies = way;
		snapTo(feet.x, feet.y, feet.z, turned, 0F);
		setYHeadRot(turned);
		setYBodyRot(turned);
	}

	/** On their back if there is room, or whichever other way has it, with ground under them before without. */
	private Vec3 room(Vec3 feet) {
		Vec3 back = Vec3.directionFromRotation(0F, yaw).scale(-LENGTH), clear = null;
		for (int turn : new int[] {0, 45, -45, 90, -90, 135, -135, 180}) {
			Vec3 way = back.yRot((float) Math.toRadians(turn));
			AABB box = lying(feet, way).deflate(0, 0.02, 0);
			if (!level().noCollision(box)) continue;
			Vec3 head = feet.add(way.scale(0.8));
			if (!level().noCollision(new AABB(head, head).inflate(0.1, 0, 0.1).expandTowards(0, -0.4, 0))) return way;
			if (clear == null) clear = way;
		}
		return clear == null ? Vec3.ZERO : clear;
	}

	private static AABB lying(Vec3 feet, Vec3 way) {
		return new AABB(feet, feet.add(way)).inflate(HALF_WIDTH, 0, HALF_WIDTH).expandTowards(0, -LIFT, 0).expandTowards(0, HEIGHT - LIFT, 0);
	}

	/** The whole of them can be hit, and not only the feet, which is all the game gives a sleeper. */
	@Override
	protected AABB makeBoundingBox(Vec3 position) {
		return lies == null ? super.makeBoundingBox(position) : lying(position, lies);
	}

	/** Once it is in the world, and while its player is still seen standing there. */
	void fall() {
		if (lies == null) return;
		ServerLevel level = (ServerLevel) level();
		for (double along : new double[] {0.18, 0.5, 0.82}) {
			Hold hold = new Hold(level, this, along);
			hold.follow();
			if (level.addFreshEntity(hold)) holds.add(hold);
		}
		HitResult under = level.clip(new ClipContext(position(), position().add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 feet = under.getType() == HitResult.Type.MISS ? position() : under.getLocation().add(0, LIFT, 0);
		Vec3 going = whose.getKnownMovement();
		Vec3 push = new Vec3(going.x * 0.7, 0, going.z * 0.7).add(lies.scale(0.05));
		PandoricalApi.bodies().fall(whose, push, new BodyApi.Landing(null, getId(), feet, getYRot()));
	}

	/** Where its player is to stand again, facing as they were: a hair over the floor, which rounding could put them under. */
	Away spot() {
		return new Away(level().dimension(), lies == null ? position() : position().add(0, 0.01 - LIFT, 0), yaw, pitch, false);
	}

	@Override
	public void tick() {
		super.tick();
		for (Hold hold : holds) hold.follow();
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);
		holds.forEach(Entity::discard);
	}

	@Override
	public boolean isPushable() {
		return lies == null && super.isPushable();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Controls.bodyHurt(whose, this, level, source, amount);
		return true;
	}

	/** Its clothes are copies: nothing of them is ever dropped. */
	@Override
	protected void dropEquipment(ServerLevel level) {}

	@Override
	public ItemStack getPickResult() {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** Part of somebody lying down that a player's own game will let them hit: to it a sleeper is a speck at their feet. */
	static class Hold extends Interaction {
		private final Body body;
		private final double along;

		private Hold(ServerLevel level, Body body, double along) {
			super(EntityTypes.INTERACTION, level);
			this.body = body;
			this.along = along;
			((InteractionAccess) this).polymorph$setWidth(0.6F);
			((InteractionAccess) this).polymorph$setHeight((float) HEIGHT);
		}

		private void follow() {
			Vec3 at = body.position().add(body.lies.scale(along));
			setPos(at.x, at.y - LIFT, at.z);
		}

		@Override
		public boolean skipAttackInteraction(Entity source) {
			if (source instanceof Player player && !body.isRemoved()) player.attack(body);
			return true;
		}

		@Override
		public boolean shouldBeSaved() {
			return false;
		}
	}
}
