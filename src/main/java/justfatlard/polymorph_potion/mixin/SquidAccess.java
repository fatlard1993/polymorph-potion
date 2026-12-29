package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Squid.class)
public interface SquidAccess {
	@Accessor("movementVector")
	void polymorph$setMovementVector(Vec3 way);
}
