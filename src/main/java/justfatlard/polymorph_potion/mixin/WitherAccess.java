package justfatlard.polymorph_potion.mixin;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WitherBoss.class)
public interface WitherAccess {
	@Accessor("bossEvent")
	ServerBossEvent polymorph$bar();

	@Invoker("performRangedAttack")
	void polymorph$shoot(int head, double x, double y, double z, boolean dangerous);
}
