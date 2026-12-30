package com.redcom1988.tomsstoragesablefix.mixin;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

//calculating the signal distance

@Mixin(value = StorageTerminalBlockEntity.class, remap = false)
public abstract class StorageTerminalBlockEntityMixin {

    @Redirect(
            method = "canInteractWith",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;distanceToSqr(DDD)D"
            ),
            remap = false
    )
    private double tomsstoragesablefix$projectSubLevelTerminal(
            Player player,
            double x,
            double y,
            double z) {

        final BlockEntity blockEntity = (BlockEntity) (Object) this;
        final Level level = blockEntity.getLevel();
        final BlockPos worldPosition = blockEntity.getBlockPos();

        if (level != null) {
            final SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null && container.inBounds(worldPosition)) {
                final LevelPlot plot = container.getPlot(new ChunkPos(worldPosition));
                if (plot != null) {
                    final SubLevel subLevel = plot.getSubLevel();
                    if (subLevel != null && !subLevel.isRemoved()) {
                        final Vector3d projectedPos = new Vector3d(x, y, z);
                        subLevel.logicalPose().transformPosition(projectedPos);

                        final double dx = projectedPos.x() - player.getX();
                        final double dy = projectedPos.y() - player.getY();
                        final double dz = projectedPos.z() - player.getZ();
                        return dx * dx + dy * dy + dz * dz;
                    }
                }
            }
        }

        // Keep vanilla behavior
        return player.distanceToSqr(x, y, z);
    }
}
