package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.PolymorphDrinkItem;
import justfatlard.polymorph_potion.PolymorphPotionItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What a recipe's fixed output cannot say: whose egg or head went in, and what a bottle's label reads. */
@Mixin(BrewingRecipe.class)
public abstract class BrewingRecipeMixin {
	@Shadow @Final private ItemStackTemplate output;

	@Inject(method = "matches(Lnet/minecraft/world/item/crafting/BrewingInput;)Z", at = @At("RETURN"), cancellable = true)
	private void polymorph$ofSomeKind(BrewingInput input, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() && output.item().value() instanceof PolymorphDrinkItem && PolymorphDrinkItem.brewedOf(input) == null) cir.setReturnValue(false);
	}

	@Inject(method = "assemble(Lnet/minecraft/world/item/crafting/BrewingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
	private void polymorph$label(BrewingInput input, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack made = cir.getReturnValue();
		if (made.getItem() instanceof PolymorphDrinkItem drink) drink.fill(made, PolymorphDrinkItem.brewedOf(input));
		else if (made.getItem() instanceof PolymorphPotionItem potion) potion.label(made);
	}
}
