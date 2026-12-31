package justfatlard.polymorph_potion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** A floor in the sky, apart from every other test's, and somebody on it. */
final class Stage {
	private static int made;
	/** Where the first floor's test stands: every floor is measured from there, so that none reaches another. */
	private static BlockPos first;

	static final Input STILL = Input.EMPTY;
	static final Input AHEAD = new Input(true, false, false, false, false, false, false);
	static final Input SNEAK = new Input(false, false, false, false, false, true, false);

	final GameTestHelper helper;
	final ServerLevel level;
	/** The middle of the floor, the block to stand in. */
	final BlockPos middle;

	/** What is due, and at which tick of this stage's own clock. */
	private final Map<Runnable, Integer> due = new LinkedHashMap<>();
	private final List<Stage> others;
	private final List<Mob> mobs = new ArrayList<>();
	private int clock;

	/** @param others stages whose creatures this one's clock has to wait for as well */
	Stage(GameTestHelper helper, Stage... others) {
		this.others = List.of(others);
		this.helper = helper;
		level = helper.getLevel();
		int at = made++;
		if (first == null) first = helper.absolutePos(BlockPos.ZERO).atY(150);
		middle = first.offset(100 + at % 8 * 96, 0, 100 + at / 8 * 96);
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			level.setChunkForced((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z, true);
		}
		fill(-14, -1, -14, 14, -1, 14, Blocks.STONE);
		helper.onEachTick(this::tick);
	}

	/**
	 * Ticks after every creature on it has begun to tick, by its own count, which can be long after the test's start.
	 */
	void after(int ticks, Runnable what) {
		due.put(what, clock + ticks);
	}

	private boolean running() {
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (!level.isPositionEntityTicking(middle.offset(x * 16, 0, z * 16))) return false;
		}
		if (mobs.stream().anyMatch(mob -> !mob.isRemoved() && mob.tickCount < 2)) return false;
		return others.stream().allMatch(Stage::running);
	}

	private void tick() {
		if (clock == 0 && !running()) return;
		clock++;
		for (var entry : List.copyOf(due.entrySet())) {
			if (entry.getValue() > clock || due.remove(entry.getKey()) == null) continue;
			entry.getKey().run();
		}
	}

	void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block with) {
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(x1, y1, z1), middle.offset(x2, y2, z2))) level.setBlock(pos, with.defaultBlockState(), 2);
	}

	/** Looking south, so that ahead is up the z axis. */
	ServerPlayer player(String name, double x, double z) {
		ServerPlayer player = ServerSmoke.player(helper, name, GameType.SURVIVAL);
		player.teleportTo(level, middle.getX() + 0.5 + x, middle.getY(), middle.getZ() + 0.5 + z, java.util.Set.of(), 0F, 0F, true);
		return player;
	}

	<T extends Mob> T mob(EntityType<T> type, double x, double y, double z) {
		T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(middle.getX() + 0.5 + x, middle.getY() + y, middle.getZ() + 0.5 + z, 0F, 0F);
		mob.setPersistenceRequired();
		check(level.addFreshEntity(mob), type + " would not be put in the world");
		mobs.add(mob);
		return mob;
	}

	static void press(ServerPlayer player, Input keys) {
		player.setLastClientInput(keys);
		player.setShiftKeyDown(keys.shift());
	}

	void be(ServerPlayer player, Mob mob) {
		check(Refusals.of(player, mob) == null, "refused " + mob);
		check(Controls.start(player, mob, Main.TICKS[0]), "could not be " + mob);
		player.forceSetRotation(0F, false, 0F, false);
	}

	void check(boolean so, String otherwise) {
		helper.assertTrue(so, otherwise + (so ? "" : " (tick " + clock + " of the floor, creatures' own: " + mobs.stream().map(mob -> mob.tickCount).toList() + ")"));
	}

	/** Everybody off, and the floor's own creatures gone, though not a dreamer's from another floor: a dream picks its host from everybody on. */
	void done(ServerPlayer... players) {
		for (ServerPlayer player : players) ServerSmoke.leave(player);
		level.getEntitiesOfClass(Mob.class, new AABB(middle).inflate(24), mob -> !Controls.dreamed(mob)).forEach(Mob::discard);
		helper.succeed();
	}
}
