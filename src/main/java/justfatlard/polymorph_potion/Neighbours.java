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

	private static final @Nullable Class<?> DRAGON = type("wild-dragons-justfatlard", "justfatlard.wild_dragons.WildDragon");
	private static final @Nullable Class<?> DRAGON_MOOD_TYPE = type("wild-dragons-justfatlard", "justfatlard.wild_dragons.WildDragon$Mood");
	private static final @Nullable MethodHandle DRAGON_MOOD = mood("setMood");
	private static final @Nullable MethodHandle DRAGON_MOOD_NOW = mood("mood");

	private static @Nullable Class<?> type(String mod, String type) {
		if (!FabricLoader.getInstance().isModLoaded(mod)) return null;
		try {
			return Class.forName(type);
		} catch (ClassNotFoundException e) {
			Main.LOGGER.error("{} no longer has {}: its mobs are treated as any other", mod, type, e);
			return null;
		}
	}

	private static @Nullable MethodHandle mood(String method) {
		if (DRAGON == null || DRAGON_MOOD_TYPE == null) return null;
		try {
			boolean sets = method.equals("setMood");
			return MethodHandles.publicLookup().findVirtual(DRAGON, method, sets ? MethodType.methodType(void.class, DRAGON_MOOD_TYPE) : MethodType.methodType(DRAGON_MOOD_TYPE))
				.asType(sets ? MethodType.methodType(void.class, Mob.class, Enum.class) : MethodType.methodType(Object.class, Mob.class));
		} catch (ReflectiveOperationException e) {
			Main.LOGGER.error("Wild Dragons no longer has WildDragon.{}: its dragons only fly", method, e);
			return null;
		}
	}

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

	/** One that flies and fights by a thinking all its own, which has to be left out while somebody is it. */
	static boolean wildDragon(Mob mob) {
		return DRAGON != null && DRAGON.isInstance(mob);
	}

	/** Has a wild dragon go about it as this mood of hers would. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	static void setMood(Mob dragon, String mood) {
		if (DRAGON_MOOD == null) return;
		try {
			DRAGON_MOOD.invokeExact(dragon, (Enum) Enum.valueOf((Class) DRAGON_MOOD_TYPE, mood));
		} catch (Throwable e) {
			throw new IllegalStateException("Wild Dragons could not turn " + dragon + " to " + mood, e);
		}
	}

	/** Whether a wild dragon is still at the attack she was turned to. */
	static boolean attacking(Mob dragon) {
		if (DRAGON_MOOD_NOW == null) return false;
		try {
			return switch (((Enum<?>) (Object) DRAGON_MOOD_NOW.invokeExact(dragon)).name()) {
				case "BREATHING", "SWOOPING", "SPITTING" -> true;
				default -> false;
			};
		} catch (Throwable e) {
			throw new IllegalStateException("Wild Dragons could not say what " + dragon + " is at", e);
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
