package justfatlard.polymorph_potion.mixin;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mannequin.class)
public interface MannequinAccess {
	@Invoker("setProfile")
	void polymorph$setProfile(ResolvableProfile profile);

	@Invoker("setHideDescription")
	void polymorph$setHideDescription(boolean hide);
}
