package com.hollingsworth.arsnouveau.api.camera;

import com.hollingsworth.arsnouveau.common.entity.ScryerCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public interface ICameraMountable {

    default void mountCamera(Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            ScryerCamera.mount(serverLevel, pos, serverPlayer, this);
        }
    }

    void startViewing();

    void stopViewing();
}
