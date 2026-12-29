package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.animal.fox.Fox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Fox.class)
public interface FoxAccess {
	@Invoker("clearStates")
	void polymorph$clearStates();
}
