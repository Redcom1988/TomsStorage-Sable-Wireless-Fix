package com.redcom1988.tomsstoragesablefix.mixin;

import com.tom.storagemod.Content;
import com.tom.storagemod.StorageTags;
import com.tom.storagemod.components.WorldPos;
import com.tom.storagemod.item.AdvWirelessTerminalItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AdvWirelessTerminalItem.class, remap = false)
public abstract class AdvWirelessTerminalItemBindingMixin {

    @Inject(
            method = "useOn",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void tomsstoragesablefix$bindSubLevelTerminal(
            UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir) {

        if (!context.isSecondaryUseActive() || context.getLevel().isClientSide) {
            return;
        }

        final Player player = context.getPlayer();
        if (player == null) {
            return;
        }

        final Level level = context.getLevel();
        BlockPos targetPos = context.getClickedPos();

        if (!level.getBlockState(targetPos).is(StorageTags.REMOTE_ACTIVATE)) {
            // On moving sublevels the client hit result can point at a different block.
            // Use a server-side raycast with the current sublevel pose instead.
            targetPos = null;
            final HitResult hit = player.pick(64.0D, 0.0F, false);
            if (hit instanceof final BlockHitResult blockHit
                    && blockHit.getType() == HitResult.Type.BLOCK
                    && level.getBlockState(blockHit.getBlockPos()).is(StorageTags.REMOTE_ACTIVATE)) {
                targetPos = blockHit.getBlockPos();
            }
        }

        if (targetPos == null) {
            return;
        }

        final ItemStack stack = context.getItemInHand();
        stack.applyComponents(DataComponentPatch.builder()
                .set(Content.boundPosComponent.get(), new WorldPos(level.dimension(), targetPos))
                .build());
        player.displayClientMessage(Component.translatable("chat.toms_storage.terminal_bound"), true);
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
