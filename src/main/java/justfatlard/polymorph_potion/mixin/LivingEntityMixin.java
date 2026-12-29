package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** To the world a controlling player is not there: only their mob is. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = {"canBeSeenByAnyone", "isAffectedByPotions", "isPushable"}, at = @At("HEAD"), cancellable = true)
	private void polymorph$notThere(CallbackInfoReturnable<Boolean> cir) {
		if (Controls.controlling((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}
}
