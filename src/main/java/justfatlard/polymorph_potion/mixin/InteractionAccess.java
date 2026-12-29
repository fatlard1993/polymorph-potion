package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.Interaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Interaction.class)
public interface InteractionAccess {
	@Invoker("setWidth")
	void polymorph$setWidth(float width);

	@Invoker("setHeight")
	void polymorph$setHeight(float height);
}
