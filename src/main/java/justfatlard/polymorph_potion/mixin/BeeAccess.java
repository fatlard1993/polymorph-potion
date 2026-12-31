package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Bee.class)
public interface BeeAccess {
	@Invoker("setHasNectar")
	void polymorph$setHasNectar(boolean has);

	@Invoker("getCropsGrownSincePollination")
	int polymorph$cropsGrown();

	@Invoker("incrementNumCropsGrownSincePollination")
	void polymorph$grewCrop();
}
