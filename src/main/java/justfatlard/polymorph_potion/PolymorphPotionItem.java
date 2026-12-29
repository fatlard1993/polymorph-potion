package justfatlard.polymorph_potion;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Thrown as a splash potion is, for as many ticks as its strength gives of being whoever it hits. */
public final class PolymorphPotionItem extends Item {
	public final int ticks;

	PolymorphPotionItem(Properties properties, int ticks) {
		super(properties);
		this.ticks = ticks;
	}

	/** On the bottle itself: a player's game is not told what an item says of its own accord. */
	public void label(ItemStack stack) {
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.translatableWithFallback("item." + Main.MOD_ID + ".polymorph_potion.lore", "Splash yourself and a mob to be it (%s)", Main.clock(ticks))
				.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.BLUE)))));
	}

	ItemStack labelled() {
		ItemStack stack = new ItemStack(this);
		label(stack);
		return stack;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		if (stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().isEmpty()) label(stack);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS,
			0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
		if (!level.isClientSide()) {
			ThrownPolymorph thrown = new ThrownPolymorph(level, player, held.copyWithCount(1));
			thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), -20F, 0.7F, 1F);
			level.addFreshEntity(thrown);
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		held.consume(1, player);
		return InteractionResult.SUCCESS;
	}
}
