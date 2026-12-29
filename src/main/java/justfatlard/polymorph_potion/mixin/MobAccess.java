package justfatlard.polymorph_potion.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobAccess {
	@Accessor("goalSelector")
	GoalSelector polymorph$goals();

	@Invoker("customServerAiStep")
	void polymorph$customServerAiStep(ServerLevel level);
}
