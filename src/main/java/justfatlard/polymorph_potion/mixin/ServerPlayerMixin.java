package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The hearts a controlling player is shown are their mob's; their own are left as they are. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@ModifyArg(method = "doTick", index = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/protocol/game/ClientboundSetHealthPacket;<init>(FIF)V"))
	private float polymorph$mobsHearts(float own) {
		return Controls.hearts((ServerPlayer) (Object) this, own);
	}
}
