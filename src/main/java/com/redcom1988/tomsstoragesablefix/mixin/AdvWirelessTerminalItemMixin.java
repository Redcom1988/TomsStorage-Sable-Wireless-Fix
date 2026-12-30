package com.redcom1988.tomsstoragesablefix.mixin;

import com.tom.storagemod.Content;
import com.tom.storagemod.StorageTags;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.components.WorldPos;
import com.tom.storagemod.item.AdvWirelessTerminalItem;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AdvWirelessTerminalItem.class, remap = false)
public abstract class AdvWirelessTerminalItemMixin {

    @Inject(
            method = "activateTerminal",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void tomsstoragesablefix$activateSubLevelTerminal(
            Level worldIn,
            ItemStack stack,
            Player playerIn,
            InteractionHand handIn,
            CallbackInfoReturnable<InteractionResult> cir) {

        final WorldPos pos = stack.get(Content.boundPosComponent.get());
        if (pos == null) {
            return;
        }

        if (worldIn.isClientSide) {
            cir.setReturnValue(InteractionResult.CONSUME);
            return;
        }

        if (worldIn.getServer() == null) {
            return;
        }

        final ServerLevel termWorld = worldIn.getServer().getLevel(pos.dim());
        if (termWorld == null) {
            return;
        }

        final SubLevelContainer container = SubLevelContainer.getContainer(termWorld);
        if (container == null) {
            return;
        }

        final BlockPos boundPos = tomsstoragesablefix$resolveSubLevelPos(container, pos.pos());
        if (boundPos == null) {
            // Keep vanilla behavior
            return;
        }

        final LevelPlot plot = container.getPlot(new ChunkPos(boundPos));
        if (plot == null) {
            return;
        }

        final SubLevel subLevel = plot.getSubLevel();
        if (subLevel == null || subLevel.isRemoved()) {
            return;
        }

        final LevelChunk chunk = container.getChunk(new ChunkPos(boundPos));
        if (chunk == null) {
            playerIn.displayClientMessage(Component.translatable("chat.toms_storage.terminal_not_loaded"), true);
            cir.setReturnValue(InteractionResult.PASS);
            return;
        }

        final BlockState state = chunk.getBlockState(boundPos);
        if (!state.is(StorageTags.REMOTE_ACTIVATE)) {
            playerIn.displayClientMessage(Component.translatable("chat.toms_storage.terminal_invalid_block"), true);
            cir.setReturnValue(InteractionResult.PASS);
            return;
        }

        final BlockEntity blockEntity = chunk.getBlockEntity(boundPos);
        if (!(blockEntity instanceof StorageTerminalBlockEntity terminal)) {
            return;
        }

        if (terminal.canInteractWith(playerIn, false)) {
            playerIn.openMenu(terminal);
            cir.setReturnValue(InteractionResult.SUCCESS);
        } else {
            playerIn.displayClientMessage(Component.translatable("chat.toms_storage.terminal_out_of_range"), true);
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    private static BlockPos tomsstoragesablefix$resolveSubLevelPos(
            SubLevelContainer container,
            BlockPos boundPos) {

        if (container.inBounds(boundPos)) {
            return boundPos;
        }

        // Old bindings can store the world position of a terminal that is now in a sublevel.
        final org.joml.Vector3d worldCenter = new org.joml.Vector3d(
                boundPos.getX() + 0.5D,
                boundPos.getY() + 0.5D,
                boundPos.getZ() + 0.5D);

        for (final SubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel == null || subLevel.isRemoved()) {
                continue;
            }
            if (!subLevel.boundingBox().contains(worldCenter)) {
                continue;
            }

            final org.joml.Vector3d localPos = new org.joml.Vector3d(worldCenter);
            subLevel.logicalPose().transformPositionInverse(localPos);
            final BlockPos plotPos = BlockPos.containing(localPos.x, localPos.y, localPos.z);
            if (container.inBounds(plotPos)) {
                return plotPos;
            }
        }

        return null;
    }
}
