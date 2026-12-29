package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import justfatlard.polymorph_potion.Steering;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobMixin {
	@Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
	private void polymorph$steer(CallbackInfo info) {
		if (Controls.controlled((Mob) (Object) this) && Steering.steer((Mob) (Object) this)) info.cancel();
	}

	/** Neither distance nor peace takes a mob from under whoever is being it. */
	@Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
	private void polymorph$stay(CallbackInfo info) {
		if (Controls.controlled((Mob) (Object) this)) info.cancel();
	}
}
