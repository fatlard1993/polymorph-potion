package justfatlard.polymorph_potion;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** An enderman's block, taken and put down by the player who is it, and wherever that player might have done so by hand. */
final class Carrying {
	private Carrying() {}

	private static final double REACH = 4;

	/** False when there was nothing it could do there. */
	static boolean takeOrPut(Control control, Enderman enderman) {
		ServerLevel level = (ServerLevel) enderman.level();
		if (control.dream || !level.getGameRules().get(GameRules.MOB_GRIEFING)) return false;
		Vec3 eyes = enderman.getEyePosition();
		BlockHitResult seen = level.clip(new ClipContext(eyes, eyes.add(control.player.getLookAngle().scale(REACH)),
			ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, enderman));
		if (seen.getType() != HitResult.Type.BLOCK) return false;
		return enderman.getCarriedBlock() == null ? take(control.player, enderman, level, seen.getBlockPos()) : put(control.player, enderman, level, seen);
	}

	/** Only what is all there again when it is put down: a pair of slabs would come back as one, and a chest empty. */
	private static boolean take(ServerPlayer player, Enderman enderman, ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(BlockTags.ENDERMAN_HOLDABLE) || !(state.getBlock().asItem() instanceof BlockItem)) return false;
		if (!player.mayBuild() || !level.mayInteract(player, pos)) return false;
		BlockEntity holds = level.getBlockEntity(pos);
		if (holds != null || state.getValueOrElse(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM) == SlabType.DOUBLE) return false;
		if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, holds)) return false;
		level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
		level.removeBlock(pos, false);
		level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(enderman, state));
		PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, pos, state, holds);
		enderman.setCarriedBlock(state.getBlock().defaultBlockState());
		return true;
	}

	private static boolean put(ServerPlayer player, Enderman enderman, ServerLevel level, BlockHitResult against) {
		ItemStack carried = new ItemStack(enderman.getCarriedBlock().getBlock());
		if (!(carried.getItem() instanceof BlockItem item)) return false;
		BlockPlaceContext place = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, carried, against);
		if (!level.mayInteract(player, place.getClickedPos()) || !player.mayUseItemAt(place.getClickedPos(), against.getDirection(), carried)) return false;
		if (!item.place(place).consumesAction()) return false;
		enderman.setCarriedBlock(null);
		return true;
	}
}
