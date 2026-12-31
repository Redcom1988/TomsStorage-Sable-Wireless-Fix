package com.redcom1988.tomsstoragesablefix.mixin;

import com.redcom1988.tomsstoragesablefix.LegacyBindingStore;
import com.tom.storagemod.Content;
import com.tom.storagemod.block.AbstractStorageTerminalBlock;
import com.tom.storagemod.components.WorldPos;

import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = AbstractStorageTerminalBlock.class, remap = false)
public abstract class AbstractStorageTerminalBlockAssemblyMixin implements BlockSubLevelAssemblyListener {

    @Override
    public void afterMove(ServerLevel originLevel, ServerLevel resultingLevel, BlockState newState,
            BlockPos oldPos, BlockPos newPos) {
        final MinecraftServer server = originLevel.getServer();
        if (server == null) {
            return;
        }

        final ResourceKey<Level> fromDim = originLevel.dimension();
        final ResourceKey<Level> toDim = resultingLevel.dimension();

        LegacyBindingStore.get(server).record(fromDim, oldPos, toDim, newPos);

        for (final ServerPlayer player : server.getPlayerList().getPlayers()) {
            updatePlayerBindings(player, fromDim, oldPos, toDim, newPos);
        }
    }

    private static void updatePlayerBindings(ServerPlayer player, ResourceKey<Level> fromDim, BlockPos oldPos,
            ResourceKey<Level> toDim, BlockPos newPos) {
        boolean changed = false;
        final Inventory inventory = player.getInventory();

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (updateStack(inventory.getItem(i), fromDim, oldPos, toDim, newPos)) {
                changed = true;
            }
        }

        if (updateStack(player.getOffhandItem(), fromDim, oldPos, toDim, newPos)) {
            changed = true;
        }

        if (changed) {
            inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
        }
    }

    private static boolean updateStack(ItemStack stack, ResourceKey<Level> fromDim, BlockPos oldPos,
            ResourceKey<Level> toDim, BlockPos newPos) {
        final WorldPos bound = stack.get(Content.boundPosComponent.get());
        if (bound == null || !bound.dim().equals(fromDim) || !bound.pos().equals(oldPos)) {
            return false;
        }

        stack.applyComponents(DataComponentPatch.builder()
                .set(Content.boundPosComponent.get(), new WorldPos(toDim, newPos.immutable()))
                .build());
        return true;
    }
}
