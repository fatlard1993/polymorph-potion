package justfatlard.polymorph_potion;

import java.util.UUID;
import justfatlard.pandorical.api.PandoricalApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.jspecify.annotations.Nullable;

/** Who may not be controlled, and by whom. */
final class Refusals {
	private Refusals() {}

	static final TagKey<EntityType<?>> REFUSED = TagKey.create(Registries.ENTITY_TYPE, Main.id("refused"));

	/** Why this player may be nobody at all now, or null if they may. */
	static @Nullable Component of(ServerPlayer player) {
		if (Controls.of(player) != null || player.isSpectator() || !player.isAlive() || player.isSleeping() || PandoricalApi.isHeld(player)) {
			return Main.say("cannot", "Nothing happens");
		}
		if (PandoricalApi.visits().heldBy(player) != null) return Main.say("refused.visit", "It does nothing here");
		return null;
	}

	/** Why this player may not control this mob now, or null if they may. */
	static @Nullable Component of(ServerPlayer player, Mob mob) {
		Component refusal = of(player);
		if (refusal != null) return refusal;
		if (Controls.of(mob) != null || Neighbours.possessed(mob)) return Main.say("refused.taken", "Somebody has it already");
		if (mob.isVehicle()) return Main.say("refused.ridden", "Not with a rider on it");
		if (mob.is(REFUSED)) return Main.say("refused.mighty", "It is too strong for that");
		if (mob.hasCustomName()) return Main.say("refused.named", "It knows its own name too well");
		if (mob instanceof Villager villager && working(villager)) return Main.say("refused.working", "It has work to do");
		UUID owner = Neighbours.ownerOf(mob);
		if (owner != null && !owner.equals(player.getUUID())) return Main.say("refused.owned", "It is somebody else's");
		if (!mob.isEffectiveAi() || mob.isDeadOrDying() || mob.level() != player.level()) return Main.say("cannot", "Nothing happens");
		return null;
	}

	static boolean working(Villager villager) {
		var profession = villager.getVillagerData().profession();
		return !profession.is(VillagerProfession.NONE) && !profession.is(VillagerProfession.NITWIT);
	}

	/** Whether a mob is kept from dying of being controlled, and put back where it was after. */
	static boolean cherished(Mob mob) {
		return Neighbours.ownerOf(mob) != null || mob instanceof Villager;
	}
}
