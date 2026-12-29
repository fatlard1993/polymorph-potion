package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccess {
	@Invoker("setPosRotInterpolationDuration")
	void polymorph$setPosRotInterpolationDuration(int ticks);
}
