package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
	private void polymorph$hide(ServerPlayer from, CallbackInfoReturnable<Boolean> cir) {
		if (Controls.hidden((Entity) (Object) this, from)) cir.setReturnValue(false);
	}

	/** A controlling player stands inside their mob: neither shoves the other, nor anybody else twice over. */
	@Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
	private void polymorph$noShove(Entity other, CallbackInfo info) {
		if (Controls.controlling((Entity) (Object) this) || Controls.controlling(other)) info.cancel();
	}

	@Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
	private void polymorph$noPortal(boolean ignorePassenger, CallbackInfoReturnable<Boolean> cir) {
		if (Controls.controlled((Entity) (Object) this) || Controls.controlling((Entity) (Object) this)) cir.setReturnValue(false);
	}

	/** No boat or cart scoops one up. */
	@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
	private void polymorph$noRide(Entity vehicle, boolean force, boolean tell, CallbackInfoReturnable<Boolean> cir) {
		if (Controls.controlled((Entity) (Object) this)) cir.setReturnValue(false);
	}

	/** A mob made for somebody is not in the world a crash leaves behind. */
	@Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
	private void polymorph$onlyMade(CallbackInfoReturnable<Boolean> cir) {
		if (Controls.made((Entity) (Object) this)) cir.setReturnValue(false);
	}
}
