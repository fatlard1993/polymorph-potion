package justfatlard.polymorph_potion.mixin;

import justfatlard.polymorph_potion.Controls;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every click and key of a controlling player's, which is their mob's and never their own body's. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PacketsMixin {
	private static final String ON_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

	@Shadow
	public ServerPlayer player;

	@Inject(method = {"handlePunch", "handleAttack"}, cancellable = true,
		at = @At(value = "INVOKE", target = ON_THREAD, shift = At.Shift.AFTER))
	private void polymorph$left(CallbackInfo info) {
		if (Controls.took(player, Controls.Click.LEFT)) info.cancel();
	}

	@Inject(method = {"handleUseItem", "handleUseItemOn", "handleInteract"}, cancellable = true,
		at = @At(value = "INVOKE", target = ON_THREAD, shift = At.Shift.AFTER))
	private void polymorph$right(CallbackInfo info) {
		if (Controls.took(player, Controls.Click.RIGHT)) info.cancel();
	}

	/** The swap key too, which a client sends whatever it holds; dropping and digging are nothing. */
	@Inject(method = "handlePlayerAction", cancellable = true,
		at = @At(value = "INVOKE", target = ON_THREAD, shift = At.Shift.AFTER))
	private void polymorph$action(ServerboundPlayerActionPacket packet, CallbackInfo info) {
		boolean swap = packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND;
		if (Controls.took(player, swap ? Controls.Click.RIGHT : Controls.Click.INVENTORY)) info.cancel();
	}

	@Inject(method = {"handleContainerClick", "handlePlaceRecipe", "handleContainerButtonClick", "handleSetCreativeModeSlot",
		"handlePickItemFromBlock", "handlePickItemFromEntity"}, cancellable = true,
		at = @At(value = "INVOKE", target = ON_THREAD, shift = At.Shift.AFTER))
	private void polymorph$pack(CallbackInfo info) {
		if (Controls.took(player, Controls.Click.INVENTORY)) info.cancel();
	}

	@Inject(method = {"handlePlayerCommand", "handlePlayerAbilities"}, cancellable = true,
		at = @At(value = "INVOKE", target = ON_THREAD, shift = At.Shift.AFTER))
	private void polymorph$body(CallbackInfo info) {
		if (Controls.took(player, Controls.Click.NOTHING)) info.cancel();
	}

	@Inject(method = "handleSetCarriedItem", at = @At("TAIL"))
	private void polymorph$turnedTo(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
		if (player.level().getServer().isSameThread()) Controls.turnedTo(player);
	}
}
