package justfatlard.polymorph_potion;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import org.jspecify.annotations.Nullable;

/** What the suite's other mods know about a mob, asked only where they are installed. */
final class Neighbours {
	private Neighbours() {}

	private static final @Nullable MethodHandle COMPANION_OWNER = find("better-companions-justfatlard",
		"justfatlard.better_companions.Companions", "ownerOf", MethodType.methodType(UUID.class, Entity.class));
	private static final @Nullable MethodHandle POSSESSED = find("copper-golem-workers-justfatlard",
		"justfatlard.copper_golem_workers.Possession", "isPossessed", MethodType.methodType(boolean.class, CopperGolem.class));

	private static @Nullable MethodHandle find(String mod, String type, String method, MethodType shape) {
		if (!FabricLoader.getInstance().isModLoaded(mod)) return null;
		try {
			return MethodHandles.publicLookup().findStatic(Class.forName(type), method, shape);
		} catch (ReflectiveOperationException e) {
			Main.LOGGER.error("{} no longer has {}.{}: its mobs are treated as anybody's", mod, type, method, e);
			return null;
		}
	}

	static @Nullable UUID ownerOf(Mob mob) {
		if (mob instanceof OwnableEntity owned) {
			EntityReference<?> owner = owned.getOwnerReference();
			if (owner != null) return owner.getUUID();
		}
		if (COMPANION_OWNER == null) return null;
		try {
			return (UUID) COMPANION_OWNER.invokeExact((Entity) mob);
		} catch (Throwable e) {
			throw new IllegalStateException("Better Companions could not say whose " + mob + " is", e);
		}
	}

	static boolean possessed(Mob mob) {
		if (POSSESSED == null || !(mob instanceof CopperGolem golem)) return false;
		try {
			return (boolean) POSSESSED.invokeExact(golem);
		} catch (Throwable e) {
			throw new IllegalStateException("Copper Golem Workers could not say who has " + mob, e);
		}
	}
}
