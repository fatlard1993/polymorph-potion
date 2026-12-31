package justfatlard.polymorph_potion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Drunk, to be a new mob of the kind whose egg or head was brewed into it. The mob is gone when it wears off. */
public final class PolymorphDrinkItem extends Item {
	private static final String KIND = "polymorph_kind";
	private static final Map<Item, EntityType<?>> HEADS = Map.of(
		Items.SKELETON_SKULL, EntityTypes.SKELETON,
		Items.WITHER_SKELETON_SKULL, EntityTypes.WITHER_SKELETON,
		Items.ZOMBIE_HEAD, EntityTypes.ZOMBIE,
		Items.CREEPER_HEAD, EntityTypes.CREEPER,
		Items.PIGLIN_HEAD, EntityTypes.PIGLIN);

	/** Who has just swallowed one. The game is still putting the empty bottle in their hand. */
	private static final Map<UUID, ItemStack> SWALLOWED = new HashMap<>();

	public final int ticks;
	private final String level;

	PolymorphDrinkItem(Properties properties, int ticks, String level) {
		super(properties);
		this.ticks = ticks;
		this.level = level;
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PolymorphDrinkItem::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SWALLOWED.clear());
	}

	/** The kind a brew comes out as: what is in the bottle already, or what goes in. Null if neither says, or it is one nobody may be. */
	public static @Nullable EntityType<?> brewedOf(BrewingInput input) {
		EntityType<?> kind = kindOf(input.input());
		if (kind == null) kind = HEADS.get(input.reagent().getItem());
		if (kind == null) kind = TypedEntityData.getType(input.reagent());
		return kind == null || kind.builtInRegistryHolder().is(Refusals.REFUSED) ? null : kind;
	}

	static @Nullable EntityType<?> kindOf(ItemStack stack) {
		if (!(stack.getItem() instanceof PolymorphDrinkItem)) return null;
		Identifier id = Identifier.tryParse(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(KIND, ""));
		return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
	}

	/** All of it on the bottle itself: a player's game is not told what an item says or does of its own accord. */
	public void fill(ItemStack stack, EntityType<?> kind) {
		CompoundTag tag = new CompoundTag();
		tag.putString(KIND, BuiltInRegistries.ENTITY_TYPE.getKey(kind).toString());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK);
		stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("item." + Main.MOD_ID + ".polymorph_drink.of", "%s Polymorph Potion%s", kind.getDescription(), level));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.translatableWithFallback("item." + Main.MOD_ID + ".polymorph_drink.lore", "Drink it to be a %s (%s)", kind.getDescription(), Main.clock(ticks))
				.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.BLUE)))));
	}

	ItemStack of(EntityType<?> kind) {
		ItemStack stack = new ItemStack(this);
		fill(stack, kind);
		return stack;
	}

	/** Why this player may not drink this here, or null if they may. */
	private static @Nullable Component refusal(ServerPlayer player, ItemStack stack) {
		Component refusal = Refusals.of(player);
		if (refusal != null) return refusal;
		EntityType<?> kind = kindOf(stack);
		if (kind == null || kind.builtInRegistryHolder().is(Refusals.REFUSED) || !kind.canSpawn(player.level())) return Main.say("cannot", "Nothing happens");
		return player.level().noCollision(kind.getSpawnAABB(player.getX(), player.getY(), player.getZ()).deflate(1.0E-3)) ? null
			: Main.say("refused.room", "There is no room here to be a %s", kind.getDescription());
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer drinker) {
			Component refusal = refusal(drinker, player.getItemInHand(hand));
			if (refusal != null) {
				drinker.sendOverlayMessage(refusal);
				return InteractionResult.FAIL;
			}
		}
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
		if (drinker instanceof ServerPlayer player) {
			Component refusal = refusal(player, stack);
			if (refusal != null) {
				player.sendOverlayMessage(refusal);
				return stack;
			}
			SWALLOWED.put(player.getUUID(), stack.copyWithCount(1));
		}
		return super.finishUsingItem(stack, level, drinker);
	}

	private static void tick(MinecraftServer server) {
		if (SWALLOWED.isEmpty()) return;
		Map<UUID, ItemStack> swallowed = Map.copyOf(SWALLOWED);
		SWALLOWED.clear();
		swallowed.forEach((id, stack) -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) return;
			// Told of the empty bottle now, or the news of it would land on the hotbar they are about to be shown.
			player.inventoryMenu.broadcastChanges();
			if (!become(player, stack) && !player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
		});
	}

	static boolean become(ServerPlayer player, ItemStack stack) {
		EntityType<?> kind = kindOf(stack);
		if (kind == null || refusal(player, stack) != null || !(stack.getItem() instanceof PolymorphDrinkItem drink)) return false;
		Mob mob = make(player.level(), kind, player.position(), player.getYRot());
		if (mob == null) return false;
		// It is what they leave behind, however far off that is.
		mob.setPersistenceRequired();
		if (Controls.startNew(player, mob, drink.ticks)) return true;
		mob.discard();
		return false;
	}

	/** A new mob to be somebody for a while, with nobody riding it or ridden by it. */
	static @Nullable Mob make(ServerLevel level, EntityType<?> kind, Vec3 at, float yaw) {
		if (!(kind.create(level, EntitySpawnReason.EVENT) instanceof Mob mob)) return null;
		mob.snapTo(at.x, at.y, at.z, yaw, 0F);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
		mob.setCanPickUpLoot(false);
		mob.stopRiding();
		mob.ejectPassengers();
		return level.addFreshEntity(mob) ? mob : null;
	}
}
