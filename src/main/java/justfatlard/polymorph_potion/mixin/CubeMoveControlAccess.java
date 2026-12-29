package justfatlard.polymorph_potion.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.world.entity.monster.cubemob.AbstractCubeMob$CubeMobMoveControl")
public interface CubeMoveControlAccess {
	@Invoker("setDirection")
	void polymorph$setDirection(float yaw, boolean aggressive);

	@Invoker("setWantedMovement")
	void polymorph$setWantedMovement(double speed);
}
