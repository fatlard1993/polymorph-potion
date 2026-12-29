package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.TurtleEggBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TurtleEggBlock.class)
public abstract class TurtleEggMixin {
	@Inject(method = "canDestroyEgg", at = @At("HEAD"), cancellable = true)
	private void polymorph$dreamsTreadLightly(ServerLevel level, BlockPos pos, Entity by, CallbackInfoReturnable<Boolean> cir) {
		if (Controls.dreamed(by)) cir.setReturnValue(false);
	}
}
