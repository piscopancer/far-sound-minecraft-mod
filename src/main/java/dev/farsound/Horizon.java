package dev.farsound;

import java.nio.file.*;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;

public final class Horizon {
    private static final Path FILE = Path.of("config","far_sound-extra-chunks.txt");
    public static volatile int extra = read();

    private static int read() {
        try {
            if (!Files.exists(FILE)) Files.writeString(FILE,"16");
            return Math.clamp(Integer.parseInt(Files.readString(FILE).trim()),0,32);
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot read Far Sound range",e);
            return 16;
        }
    }
    public static void save(int n) {
        try {
            Files.writeString(FILE,Integer.toString(n));
            extra = n;
        } catch (java.io.IOException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot save Far Sound range",e);
        }
    }

    public static int radius(ServerPlayer p) {
        int view = Math.min(p.requestedViewDistance(),p.server.getPlayerList().getViewDistance());
        return 16*(Math.clamp(view,2,32)+extra);
    }

    public static void blast(ServerLevel level, double x, double y, double z, Holder<SoundEvent> sound) {
        var rng = java.util.concurrent.ThreadLocalRandom.current();
        float pitch = .7f*(1+.2f*(rng.nextFloat()-rng.nextFloat()));
        long seed = rng.nextLong();
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(x,y,z);
            int r = radius(p);
            if (d >= 4096 && d < r*r)
                p.connection.send(new ClientboundSoundPacket(sound,SoundSource.BLOCKS,x,y,z,4,pitch,seed));
        }
    }
}
