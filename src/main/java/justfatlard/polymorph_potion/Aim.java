package justfatlard.polymorph_potion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** A place for a mob to aim at when its controller looks at nobody. Never in the world. */
final class Aim extends ArmorStand {
	Aim(ServerLevel level, Vec3 at) {
		super(level, at.x, at.y - 1, at.z);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}
}
