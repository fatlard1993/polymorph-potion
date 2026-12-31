package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractHorse.class)
public interface HorseAccess {
	@Invoker("executeRidersJump")
	void polymorph$leap(float amount, Vec3 keys);
}
