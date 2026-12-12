package com.hollingsworth.arsnouveau.api;

import com.mojang.authlib.GameProfile;
import com.suried.gtoutils.level.SharedFakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

public final class ANFakePlayer {

    public static final GameProfile PROFILE = SharedFakePlayer.PROFILE;

    private ANFakePlayer() {}

    public static FakePlayer getPlayer(ServerLevel world) {
        return SharedFakePlayer.get(world);
    }
}
