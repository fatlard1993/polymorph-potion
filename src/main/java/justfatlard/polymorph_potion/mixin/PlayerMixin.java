package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/** Sneak is held to stop, so a tap of it does not get them off the seat; and arrows are for the mob. */
	@Inject(method = {"wantsToStopRiding", "isPickable"}, at = @At("HEAD"), cancellable = true)
	private void polymorph$stayOn(CallbackInfoReturnable<Boolean> cir) {
		if (Controls.controlling((Player) (Object) this)) cir.setReturnValue(false);
	}

	/** Nothing on the ground under the mob goes into their pack. */
	@Inject(method = "touch", at = @At("HEAD"), cancellable = true)
	private void polymorph$pickNothingUp(Entity entity, CallbackInfo info) {
		if (Controls.controlling((Player) (Object) this)) info.cancel();
	}
}
