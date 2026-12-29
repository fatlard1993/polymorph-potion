package justfatlard.polymorph_potion.mixin;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public interface TrackedEntityAccess {
	@Invoker("updatePlayers")
	void polymorph$updatePlayers(List<ServerPlayer> players);
}
