package com.redcom1988.tomsstoragesablefix.mixin;

import com.tom.storagemod.Config;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.item.WirelessTerminal;
import com.tom.storagemod.util.PlayerInvUtil;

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
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//calculating the signal distance

@Mixin(value = StorageTerminalBlockEntity.class, remap = false)
public abstract class StorageTerminalBlockEntityMixin {

    @Shadow
    private int beaconLevel;

    @Inject(
            method = "canInteractWith",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void tomsstoragesablefix$projectSubLevelTerminal(
            Player player,
            boolean menuCheck,
            CallbackInfoReturnable<Boolean> cir) {

        final BlockEntity blockEntity = (BlockEntity) (Object) this;
        final Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        final BlockPos worldPosition = blockEntity.getBlockPos();
        final SubLevel subLevel = tomsstoragesablefix$getSubLevel(level, worldPosition);
        if (subLevel == null) {
            // Keep vanilla behavior
            return;
        }

        if (level.getBlockEntity(worldPosition) != blockEntity) {
            cir.setReturnValue(false);
            return;
        }

        int d = 6;
        final int termReach = PlayerInvUtil.findItem(
                player,
                i -> i.getItem() instanceof WirelessTerminal,
                0,
                i -> ((WirelessTerminal) i.getItem()).getRange(player, i));

        if (Config.get().wirelessTermBeaconLvl != -1
                && beaconLevel >= Config.get().wirelessTermBeaconLvl
                && termReach > 0) {
            if (Config.get().wirelessTermBeaconLvlCrossDim != -1
                    && beaconLevel >= Config.get().wirelessTermBeaconLvlCrossDim) {
                cir.setReturnValue(true);
            } else {
                cir.setReturnValue(player.level() == level);
            }
            return;
        }

        d = Math.max(d, termReach);
        if (menuCheck) {
            d += d / 4;
        }

        if (player.level() != level) {
            cir.setReturnValue(false);
            return;
        }

        final Vector3d projectedPos = new Vector3d(
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D);
        subLevel.logicalPose().transformPosition(projectedPos);

        final double dx = projectedPos.x() - player.getX();
        final double dy = projectedPos.y() - player.getY();
        final double dz = projectedPos.z() - player.getZ();
        final double distanceSquared = dx * dx + dy * dy + dz * dz;

        cir.setReturnValue(!(distanceSquared > (double) d * d));
    }

    private static SubLevel tomsstoragesablefix$getSubLevel(Level level, BlockPos pos) {
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !container.inBounds(pos)) {
            return null;
        }

        final LevelPlot plot = container.getPlot(new ChunkPos(pos));
        if (plot == null) {
            return null;
        }

        final SubLevel subLevel = plot.getSubLevel();
        if (subLevel == null || subLevel.isRemoved()) {
            return null;
        }

        return subLevel;
    }
}
