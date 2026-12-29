package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import justfatlard.pandorical.api.DreamApi;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.SettingsApi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The dream of being somebody else: a mob made for the night near another player, that can do no harm and is gone at waking. */
public final class PolymorphDream {
	private PolymorphDream() {}

	static final net.minecraft.resources.Identifier ID = Main.id("dream");
	static final TagKey<EntityType<?>> DREAMED = TagKey.create(Registries.ENTITY_TYPE, Main.id("dreamed"));
	private static final int LENGTH = 180 * 20;
	private static final int WEIGHT = 50;
	private static final int NEAREST = 16, FARTHEST = 32;

	static SettingsApi.Setting<Boolean> visits;

	/** Who each dreamer is near, by the dreamer, to be told once it is over. */
	private static final java.util.Map<java.util.UUID, java.util.UUID> VISITED = new java.util.HashMap<>();

	static void register() {
		visits = PandoricalApi.settings().group(Main.MOD_ID, "Polymorph Potion")
			.toggle("dream_visits", "Dreamers may visit me", true)
			.describe("Somebody asleep may dream they are a mob near you. It can hurt nothing, and you are told who it was once they wake.");
		PandoricalApi.dreams().register(DreamApi.Dream.roaming(ID, Component.translatableWithFallback("dream." + Main.MOD_ID, "Somebody else"), true, WEIGHT,
			new DreamApi.Roaming() {
				@Override
				public boolean ready(ServerPlayer player) {
					return Controls.of(player) == null;
				}

				@Override
				public boolean enter(ServerPlayer player, BlockPos bed) {
					return begin(player, bed);
				}

				@Override
				public boolean holds(ServerPlayer player) {
					return Controls.of(player) instanceof Control control && control.dream;
				}

				@Override
				public boolean leave(ServerPlayer player, DreamApi.Waking why) {
					if (Controls.of(player) instanceof Control control) Controls.end(control, Controls.Ending.WOKEN);
					return true;
				}
			}, new DreamApi.Hooks() {
				@Override
				public Component arrived(ServerPlayer player, boolean rejoined, Component said) {
					Control control = Controls.of(player);
					return control == null ? said : Main.say("dream.arrived", "You dream that you are a %s. Hold sneak to wake", control.mob.getType().getDescription());
				}
			}));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> VISITED.clear());
	}

	private static boolean begin(ServerPlayer player, BlockPos bed) {
		RandomSource random = player.getRandom();
		List<ServerPlayer> hosts = new ArrayList<>(player.level().getServer().getPlayerList().getPlayers().stream().filter(other -> other != player && hosts(other)).toList());
		Collections.shuffle(hosts, new java.util.Random(random.nextLong()));
		for (ServerPlayer host : hosts) {
			Mob mob = appear(host, random);
			if (mob == null) continue;
			if (!take(player, mob, bed)) return false;
			VISITED.put(player.getUUID(), host.getUUID());
			return true;
		}
		Mob mob = appear(player, random);
		return mob != null && take(player, mob, bed);
	}

	private static boolean take(ServerPlayer player, Mob mob, BlockPos bed) {
		if (Controls.dream(player, mob, LENGTH, bed)) return true;
		mob.discard();
		return false;
	}

	/** Somebody up and about in a world of everybody's, who has not said no. */
	static boolean hosts(ServerPlayer player) {
		return !player.isSpectator() && player.isAlive() && !player.isSleeping() && !PandoricalApi.isHeld(player)
			&& PandoricalApi.visits().heldBy(player) == null && PandoricalApi.realms().of(player.level().dimension()) == null
			&& visits.get(player);
	}

	private static @Nullable Mob appear(ServerPlayer near, RandomSource random) {
		ServerLevel level = near.level();
		List<EntityType<?>> kinds = new ArrayList<>();
		for (Holder<EntityType<?>> kind : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(DREAMED)) {
			if (level.getDifficulty() != Difficulty.PEACEFUL || kind.value().isAllowedInPeaceful()) kinds.add(kind.value());
		}
		if (kinds.isEmpty()) return null;
		EntityType<?> kind = kinds.get(random.nextInt(kinds.size()));
		Vec3 at = spot(near, kind, random);
		return at == null ? null : PolymorphDrinkItem.make(level, kind, at, random.nextFloat() * 360F);
	}

	/** Floor with room, out of their sight if there is any such. */
	private static @Nullable Vec3 spot(ServerPlayer near, EntityType<?> kind, RandomSource random) {
		ServerLevel level = near.level();
		Vec3 seen = null;
		for (int attempt = 0; attempt < 60; attempt++) {
			double angle = random.nextDouble() * Math.TAU, out = distance(random);
			BlockPos column = BlockPos.containing(near.getX() + Math.cos(angle) * out, near.getY(), near.getZ() + Math.sin(angle) * out);
			if (!level.isLoaded(column)) continue;
			for (int up = 8; up >= -8; up--) {
				BlockPos pos = column.above(up);
				Vec3 at = Vec3.atBottomCenterOf(pos);
				if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(pos).isEmpty()
					|| !level.noCollision(kind.getSpawnAABB(at.x, at.y, at.z))) continue;
				boolean hidden = level.clip(new net.minecraft.world.level.ClipContext(near.getEyePosition(), at.add(0, 1, 0),
					net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, near)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
				if (hidden) return at;
				if (seen == null) seen = at;
				break;
			}
		}
		return seen;
	}

	private static double distance(RandomSource random) {
		return NEAREST + random.nextDouble() * (FARTHEST - NEAREST);
	}

	/** Who was visited hears of it now, and not before. */
	static void over(Control control) {
		java.util.UUID visited = VISITED.remove(control.player.getUUID());
		ServerPlayer host = visited == null ? null : control.player.level().getServer().getPlayerList().getPlayer(visited);
		if (host != null) host.sendSystemMessage(Main.say("dream.told", "That %s was %s, dreaming.", control.mob.getType().getDescription(), control.player.getDisplayName())
			.withStyle(ChatFormatting.LIGHT_PURPLE));
	}
}
