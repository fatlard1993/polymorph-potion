package justfatlard.polymorph_potion;

import java.util.List;
import java.util.UUID;
import justfatlard.pandorical.api.PandoricalApi;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

/** One player being one mob: what has to be put right again when it ends, and what they see meanwhile. */
final class Control {
	/** Two rows of hearts. What has more is shown as a share of these. */
	private static final float MOST_HEARTS = 40;
	private static final Identifier MODIFIER = Main.id("controlling");

	final ServerPlayer player;
	final Mob mob;
	final Seat seat;
	final Body body;
	final boolean dream;
	/** Their game can leave out the mob they look from, and draw it as them from outside: only then are they sent it. */
	final boolean seesItself;
	/** Kept from dying, and put back where it was. */
	final boolean cherished;
	private final int length;
	private final int air, fire;
	private final ServerBossEvent bar;

	int left;
	int sneaking;
	/** Ticks its own goals still run for, at {@link #target}. */
	int acting;
	@Nullable LivingEntity target;
	int attackWait, moveWait, eggWait;
	AnimalMoves.@Nullable Lasting doing;
	/** Ticks it has been told to go and has not. */
	int stuck;
	boolean jumped;
	private double size;
	private float hearts, mostHearts;

	Control(ServerPlayer player, Mob mob, Body body, Seat seat, int length, boolean dream, boolean cherished) {
		this.player = player;
		this.mob = mob;
		this.body = body;
		this.seat = seat;
		this.length = this.left = length;
		this.dream = dream;
		this.cherished = cherished;
		seesItself = PandoricalApi.disguises().canInhabit(player);
		air = player.getAirSupply();
		fire = player.getRemainingFireTicks();
		bar = new ServerBossEvent(UUID.randomUUID(), mob.getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
	}

	/** The mob's size and no reach of their own, so every click is the mob's. */
	void shape() {
		size = Seat.size(mob);
		modify(Attributes.SCALE, size - 1);
		// The game brings the view from outside in with their size, which for what is low and long is inside it.
		modify(Attributes.CAMERA_DISTANCE, (2 + 1.5 * Math.max(mob.getBbWidth(), mob.getBbHeight())) / size / Attributes.CAMERA_DISTANCE.value().getDefaultValue() - 1);
		modify(Attributes.BLOCK_INTERACTION_RANGE, -1);
		modify(Attributes.ENTITY_INTERACTION_RANGE, -1);
	}

	/** The mob's health in hearts to show, never none: a game shown none thinks its player dead. */
	float hearts() {
		return Math.max(1, mob.getHealth() * Math.min(1, MOST_HEARTS / mob.getMaxHealth()));
	}

	private void showHearts() {
		float most = Math.min(MOST_HEARTS, mob.getMaxHealth());
		if (most != mostHearts) tellMostHearts(mostHearts = most);
		if (hearts() == hearts) return;
		hearts = hearts();
		player.resetSentInfo();
	}

	/** Only told, so that their own body keeps what health it has. */
	private void tellMostHearts(float most) {
		AttributeInstance told = new AttributeInstance(Attributes.MAX_HEALTH, changed -> {});
		told.setBaseValue(most);
		player.connection.send(new ClientboundUpdateAttributesPacket(player.getId(), List.of(told)));
	}

	private void modify(Holder<Attribute> attribute, double by) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) return;
		instance.removeModifier(MODIFIER);
		// Transient: a crash leaves nobody small.
		instance.addTransientModifier(new AttributeModifier(MODIFIER, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	void show() {
		shape();
		showHearts();
		showHotbar();
		tellTime();
		bar.addPlayer(player);
		player.sendOverlayMessage(dream
			? Main.say("dream.keys", "You dream you are a %s. Left click and right click do what it does", mob.getType().getDescription())
			: Main.say(mob instanceof Enderman ? "keys.enderman" : "keys",
				mob instanceof Enderman ? "Left click attacks, or takes and puts down a block. Right click or %s: %s" : "Left click attacks. Right click or %s: %s",
				net.minecraft.network.chat.Component.keybind("key.swapOffhand"), Moves.name(this)));
	}

	/** Follows the mob, whose eyes move as it grows, lies down or stoops. */
	void follow() {
		if (Math.abs(Seat.size(mob) - size) > 0.01) shape();
		showHearts();
		seat.follow(mob);
		seat.positionRider(player);
		player.setAirSupply(player.getMaxAirSupply());
		player.clearFire();
		player.setTicksFrozen(0);
		player.resetFallDistance();
		if (left % 20 == 0) tellTime();
	}

	private void tellTime() {
		bar.setProgress(Math.clamp(left / (float) length, 0F, 1F));
		bar.setName(dream
			? Main.say("dream.bar", "Dreaming: %s, %s. Hold sneak to wake", mob.getType().getDescription(), Main.clock(left))
			: Main.say("bar", "%s, %s. Hold sneak to stop", mob.getType().getDescription(), Main.clock(left)));
	}

	/** Their hotbar as they see it: the mob's egg, named for what a right click does. What they carry is not touched. */
	void showHotbar() {
		int selected = player.getInventory().getSelectedSlot();
		ItemStack move = SpawnEggItem.byId(mob.getType()).map(ItemStack::new).orElseGet(() -> new ItemStack(Items.STICK));
		move.set(DataComponents.CUSTOM_NAME, Moves.name(this).copy().withStyle(style -> style.withItalic(false)));
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			player.connection.send(new ClientboundSetPlayerInventoryPacket(slot, slot == selected ? move : ItemStack.EMPTY));
		}
		player.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, ItemStack.EMPTY));
	}

	/** Themselves again, though not yet anywhere in particular. */
	void unshow() {
		bar.removeAllPlayers();
		for (Holder<Attribute> attribute : List.of(Attributes.SCALE, Attributes.CAMERA_DISTANCE, Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE)) {
			AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null) instance.removeModifier(MODIFIER);
		}
		tellMostHearts(player.getMaxHealth());
		player.resetSentInfo();
		player.setAirSupply(air);
		player.setRemainingFireTicks(fire);
		player.inventoryMenu.sendAllDataToRemote();
	}
}
