package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.animal.fish.Pufferfish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Pufferfish.class)
public interface PufferfishAccess {
	@Accessor("inflateCounter")
	void polymorph$setInflateCounter(int ticks);

	@Accessor("deflateTimer")
	void polymorph$setDeflateTimer(int ticks);
}
