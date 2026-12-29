package com.hollingsworth.arsnouveau.common.entity;


import com.hollingsworth.arsnouveau.ArsNouveau;
import com.hollingsworth.arsnouveau.api.camera.ICameraMountable;
import com.hollingsworth.arsnouveau.common.block.ScryerCrystal;
import com.hollingsworth.arsnouveau.common.block.tile.ScryerCrystalTile;
import com.hollingsworth.arsnouveau.common.network.Networking;
import com.hollingsworth.arsnouveau.common.network.PacketSetCameraView;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.longs.LongArrayList;

import java.util.UUID;

/**
 * Camera work is taken from SecurityCraft:
 * https://github.com/Geforce132/SecurityCraft/blob/1.18.2/src/main/java/net/geforcemods/securitycraft/entity/camera/SecurityCamera.java
 */
public class ScryerCamera extends Entity {
    public final double cameraSpeed;
    public int screenshotSoundCooldown;
    protected int redstoneCooldown;
    protected int toggleNightVisionCooldown;
    private boolean shouldProvideNightVision;
    public float zoomAmount;
    public boolean zooming;
    private boolean loadedChunks;
    private View view;

    // 仅本次挂载成功申请的票可撤销。读档实体没有会话，不能按当前视距猜测旧票。
    private record View(ServerLevel level, UUID owner, ServerPlayer player, ScryerCrystalTile crystal, LongArrayList chunks) {
        void releaseTickets() {
            for (int i = 0; i < chunks.size(); i++) {
                long chunk = chunks.getLong(i);
                ForgeChunkManager.forceChunk(level, ArsNouveau.MODID, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
            }
        }
    }

    public ScryerCamera(EntityType<ScryerCamera> type, Level level) {
        super(type, level);
        this.cameraSpeed = 3.3d;
        this.screenshotSoundCooldown = 0;
        this.redstoneCooldown = 0;
        this.toggleNightVisionCooldown = 0;
        this.shouldProvideNightVision = false;
        this.zoomAmount = 1.0F;
        this.zooming = false;
        this.loadedChunks = false;
        this.noPhysics = true;
    }

    public ScryerCamera(Level level, BlockPos pos) {
        this(ModEntities.SCRYER_CAMERA.get(), level);
        if (level.getBlockEntity(pos) instanceof ScryerCrystalTile cam) {
            double x = pos.getX() + 0.5D;
            double y = pos.getY() + 0.5D;
            double z = pos.getZ() + 0.5D;
            if (cam.down) {
                y += 0.25D;
            }

            this.setPos(x, y, z);
            this.setInitialPitchYaw();
        } else {
            this.discard();
        }
    }

    public ScryerCamera(Level level, BlockPos pos, ScryerCamera oldCamera) {
        this(level, pos);
        oldCamera.discardCamera();
    }

    public static void mount(ServerLevel level, BlockPos pos, ServerPlayer player, ICameraMountable mount) {
        if (!(mount instanceof ScryerCrystalTile crystal) || level.getBlockEntity(pos) != crystal) return;
        var previous = player.getCamera();
        var camera = new ScryerCamera(level, pos);
        if (!level.addFreshEntity(camera)) return;

        int radius = player.server.getPlayerList().getViewDistance();
        int width = 2 * radius + 1;
        var center = new ChunkPos(pos);
        var view = new View(level, camera.getUUID(), player, crystal, new LongArrayList(width * width));
        try {
            for (int x = center.x - radius; x <= center.x + radius; x++) {
                for (int z = center.z - radius; z <= center.z + radius; z++) {
                    if (camera.isRemoved()) return;
                    if (ForgeChunkManager.forceChunk(level, ArsNouveau.MODID, view.owner, x, z, true, false)) {
                        view.chunks.add(ChunkPos.asLong(x, z));
                    }
                }
            }

            // 加载区块可能触发移除、换相机或替换水晶，确认后再接管视角。
            if (camera.isRemoved() || player.hasDisconnected() || player.getCamera() != previous || crystal.isRemoved()) return;
            camera.view = view;
        } finally {
            if (camera.view == null) {
                view.releaseTickets();
                camera.discardCamera();
            }
        }

        player.camera = camera;
        crystal.startViewing();
        if (previous instanceof ScryerCamera old && old.view != null && old.view.player == player) {
            old.discardCamera();
        }
        if (player.getCamera() == camera) {
            Networking.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), new PacketSetCameraView(camera));
        }
    }

    private void setInitialPitchYaw() {
        Direction facing = this.level.getBlockState(this.blockPosition()).getValue(ScryerCrystal.FACING);
        if (facing == Direction.NORTH) {
            this.setYRot(180.0F);
        } else if (facing == Direction.WEST) {
            this.setYRot(90.0F);
        } else if (facing == Direction.SOUTH) {
            this.setYRot(0.0F);
        } else if (facing == Direction.EAST) {
            this.setYRot(270.0F);
        } else if (facing == Direction.DOWN) {
            this.setXRot(75.0F);
        }

    }

    protected boolean repositionEntityAfterLoad() {
        return false;
    }

    public void tick() {
        if (this.level.isClientSide) {
            if (this.screenshotSoundCooldown > 0) {
                --this.screenshotSoundCooldown;
            }

            if (this.redstoneCooldown > 0) {
                --this.redstoneCooldown;
            }

            if (this.toggleNightVisionCooldown > 0) {
                --this.toggleNightVisionCooldown;
            }
        } else if (view != null) {
            if (view.player.getCamera() != this || view.player.isRemoved() || view.player.hasDisconnected()
                    || view.player.level() != view.level || view.crystal.isRemoved() || !view.crystal.getBlockPos().equals(blockPosition())) {
                discardCamera();
            }
        } else if (this.level.getBlockState(this.blockPosition()).getBlock() != BlockRegistry.SCRYERS_CRYSTAL.get()) {
            discardCamera();
        }

    }

    public float getZoomAmount() {
        return this.zoomAmount;
    }

    public boolean isCameraDown() {
        BlockEntity var2 = this.level.getBlockEntity(this.blockPosition());
        return var2 instanceof ScryerCrystalTile cam && cam.down;
    }

    public void setRotation(float yaw, float pitch) {
        this.setRot(yaw, pitch);
    }

    public void stopViewing(ServerPlayer player) {
        if (view != null && view.player == player) discardCamera();
    }

    public void discardCamera() {
        if (!isRemoved()) discard();
    }

    @Override
    public void setRemoved(RemovalReason reason) {
        // 先脱离会话，防止实体移除和方块更新回调重复撤票、扣减人数。
        var current = view;
        view = null;
        super.setRemoved(reason);
        if (current == null) return;

        current.releaseTickets();
        if (!current.crystal.isRemoved()) current.crystal.stopViewing();

        var player = current.player;
        if (player.getCamera() == this) {
            player.camera = player;
            if (!player.hasDisconnected() && !player.isRemoved()) {
                Networking.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), new PacketSetCameraView(player));
            }
        }
    }

    public void setHasLoadedChunks(int initialViewDistance) {
        this.loadedChunks = true;
    }

    public boolean hasLoadedChunks() {
        return this.loadedChunks;
    }

    protected void defineSynchedData() {
    }

    public void addAdditionalSaveData(CompoundTag tag) {
    }

    public void readAdditionalSaveData(CompoundTag tag) {
    }

    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    public boolean isAlwaysTicking() {
        return true;
    }
}
