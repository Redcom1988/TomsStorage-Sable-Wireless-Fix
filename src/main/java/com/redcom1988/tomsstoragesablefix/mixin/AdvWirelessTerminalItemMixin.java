package com.redcom1988.tomsstoragesablefix.mixin;

import com.redcom1988.tomsstoragesablefix.LegacyBindingStore;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector3d;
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
        if (pos == null || worldIn.isClientSide) {
            return;
        }

        final MinecraftServer server = worldIn.getServer();
        if (server == null) {
            return;
        }

        StorageTerminalBlockEntity terminal = findTerminal(server, pos);
        if (terminal == null) {
            // Keep vanilla behavior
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

    private static StorageTerminalBlockEntity findTerminal(MinecraftServer server, WorldPos pos) {
        final ServerLevel termWorld = server.getLevel(pos.dim());
        if (termWorld != null) {
            final SubLevelContainer container = SubLevelContainer.getContainer(termWorld);

            // Sublevel plot position
            if (container != null && container.inBounds(pos.pos())) {
                final StorageTerminalBlockEntity terminal = getSubLevelTerminal(container, pos.pos());
                if (terminal != null) {
                    return terminal;
                }
            }

            // World position of a sublevel terminal (old bindings)
            if (container != null) {
                final BlockPos plotPos = resolveWorldPosToPlot(container, pos.pos());
                if (plotPos != null) {
                    final StorageTerminalBlockEntity terminal = getSubLevelTerminal(container, plotPos);
                    if (terminal != null) {
                        return terminal;
                    }
                }
            }
        }

        // Bindings recorded before Sable assembled or disassembled the terminal
        final LegacyBindingStore.Entry entry = LegacyBindingStore.get(server).resolve(pos.dim(), pos.pos());
        if (entry != null) {
            final ServerLevel mappedWorld = server.getLevel(entry.toDim());
            if (mappedWorld != null) {
                final SubLevelContainer mappedContainer = SubLevelContainer.getContainer(mappedWorld);
                if (mappedContainer != null && mappedContainer.inBounds(entry.toPos())) {
                    final StorageTerminalBlockEntity terminal = getSubLevelTerminal(mappedContainer, entry.toPos());
                    if (terminal != null) {
                        return terminal;
                    }
                }

                if (mappedWorld.getBlockState(entry.toPos()).is(StorageTags.REMOTE_ACTIVATE)
                        && mappedWorld.getBlockEntity(entry.toPos()) instanceof StorageTerminalBlockEntity terminal) {
                    return terminal;
                }
            }
        }

        return null;
    }

    private static StorageTerminalBlockEntity getSubLevelTerminal(SubLevelContainer container, BlockPos plotPos) {
        final ChunkPos chunkPos = new ChunkPos(plotPos);
        final LevelPlot plot = container.getPlot(chunkPos);
        if (plot == null) {
            return null;
        }

        final SubLevel subLevel = plot.getSubLevel();
        if (subLevel == null || subLevel.isRemoved()) {
            return null;
        }

        final LevelChunk chunk = container.getChunk(chunkPos);
        if (chunk == null) {
            return null;
        }

        return chunk.getBlockEntity(plotPos) instanceof StorageTerminalBlockEntity terminal ? terminal : null;
    }

    private static BlockPos resolveWorldPosToPlot(SubLevelContainer container, BlockPos worldPos) {
        final Vector3d worldCenter = new Vector3d(
                worldPos.getX() + 0.5D,
                worldPos.getY() + 0.5D,
                worldPos.getZ() + 0.5D);

        for (final SubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel == null || subLevel.isRemoved()) {
                continue;
            }
            if (!subLevel.boundingBox().contains(worldCenter)) {
                continue;
            }

            final Vector3d localPos = new Vector3d(worldCenter);
            subLevel.logicalPose().transformPositionInverse(localPos);
            final BlockPos plotPos = BlockPos.containing(localPos.x, localPos.y, localPos.z);
            if (container.inBounds(plotPos)) {
                return plotPos;
            }
        }

        return null;
    }
}
