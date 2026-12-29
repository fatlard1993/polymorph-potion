package justfatlard.polymorph_potion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import justfatlard.pandorical.api.Home;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Where somebody belongs while they are not there, saved on them: where a player's body was left, and a
 * cherished mob's own spot. Every ending takes it off again, so one found on somebody nobody controls was
 * left by a crash, and they are put back.
 */
public record Away(ResourceKey<Level> dimension, Vec3 at, float yaw, float pitch, boolean sat) {
	private static final Codec<Away> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Away::dimension),
		Vec3.CODEC.fieldOf("at").forGetter(Away::at),
		Codec.FLOAT.fieldOf("yaw").forGetter(Away::yaw),
		Codec.FLOAT.fieldOf("pitch").forGetter(Away::pitch),
		Codec.BOOL.optionalFieldOf("sat", false).forGetter(Away::sat)
	).apply(instance, Away::new));

	static final AttachmentType<Away> FROM = AttachmentRegistry.createPersistent(Main.id("away"), CODEC);

	/** A player's, which finds the ship again if they lay down on one. */
	static final AttachmentType<Home> BODY = AttachmentRegistry.createPersistent(Main.id("body"), Home.CODEC);

	private static final Set<UUID> ARRIVING = new java.util.HashSet<>();
	private static final List<Mob> STRAYED = new ArrayList<>();

	static Away of(Entity entity) {
		return new Away(entity.level().dimension(), entity.position(), entity.getYRot(), entity.getXRot(),
			entity instanceof TamableAnimal pet && pet.isOrderedToSit());
	}

	static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (handler.getPlayer().hasAttached(BODY)) ARRIVING.add(handler.getPlayer().getUUID());
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && mob.hasAttached(FROM)) STRAYED.add(mob);
		});
		ServerTickEvents.END_SERVER_TICK.register(Away::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ARRIVING.clear();
			STRAYED.clear();
		});
	}

	private static void tick(MinecraftServer server) {
		if (!STRAYED.isEmpty()) {
			List<Mob> strayed = List.copyOf(STRAYED);
			STRAYED.clear();
			for (Mob mob : strayed) if (Controls.of(mob) == null && !mob.isRemoved()) sendHome(mob);
		}
		if (ARRIVING.isEmpty()) return;
		for (UUID id : List.copyOf(ARRIVING)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null && PandoricalApi.isHeld(player)) continue;
			ARRIVING.remove(id);
			if (player != null && Controls.of(player) == null) recover(player);
		}
	}

	/** Back to where the body stood when the server went down. */
	static void recover(ServerPlayer player) {
		Home body = player.removeAttached(BODY);
		if (body == null) return;
		Entity seat = player.getVehicle();
		if (seat != null && seat.entityTags().contains(Seat.TAG)) {
			player.stopRiding();
			seat.discard();
		}
		body.lead(player);
	}

	void setDown(ServerPlayer player, ServerLevel level) {
		Vec3 spot = PandoricalApi.landing().near(player, level, at.x, at.y, at.z).at();
		player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), yaw, pitch, true);
		player.resetFallDistance();
	}

	/** A cherished mob back on its own spot, sitting if it was. */
	static void sendHome(Mob mob) {
		Away from = mob.removeAttached(FROM);
		if (from == null) return;
		ServerLevel level = mob.level().getServer().getLevel(from.dimension());
		if (level == null) return;
		mob.teleportTo(level, from.at.x, from.at.y, from.at.z, Set.of(), from.yaw, from.pitch, true);
		mob.resetFallDistance();
		mob.clearFire();
		if (from.sat && mob instanceof TamableAnimal pet) pet.setOrderedToSit(true);
	}
}
