package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Ravager.class)
public interface RavagerAccess {
	@Accessor("roarTick")
	void polymorph$setRoarTick(int ticks);
}
