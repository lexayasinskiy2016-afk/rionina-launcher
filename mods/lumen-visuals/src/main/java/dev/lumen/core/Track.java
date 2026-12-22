package dev.lumen.core;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;

/** Длинный трек по кругу с плавным появлением и затиханием. */
public final class Track {
    private Track() {}
    private static final int SECONDS = 240;
    private static String name = "";
    private static CompletableFuture<CustomSounds.Pcm> data;
    private static Loop loop;

    public static void prepare(String file) {
        if (file.equals(name)) return;
        stop();
        name = file;
        data = file.isEmpty() ? null : CompletableFuture.supplyAsync(() -> {
            try { return CustomSounds.decode(CustomSounds.DIR.resolve(file), SECONDS); } catch (Throwable e) { throw new java.util.concurrent.CompletionException(e); }
        });
    }
    /** volume = 0 плавно выключает. */
    public static void want(float volume) {
        if (loop != null && (loop.isDone() || !MinecraftClient.getInstance().getSoundManager().isPlaying(loop) && loop.age > 40)) loop = null;
        if (loop != null) { loop.target = volume; return; }
        if (volume <= 0 || data == null || !data.isDone() || data.isCompletedExceptionally()) return;
        loop = new Loop(data.join());
        loop.target = volume;
        MinecraftClient.getInstance().getSoundManager().play(loop);
    }
    public static boolean playing() { return loop != null && !loop.isDone(); }
    public static void stop() { if (loop != null) MinecraftClient.getInstance().getSoundManager().stop(loop); loop = null; name = ""; data = null; }

    private static class Loop extends AbstractSoundInstance implements TickableSoundInstance {
        final CustomSounds.Pcm pcm;
        float target;
        int age;
        boolean done;
        Loop(CustomSounds.Pcm p) {
            super(Identifier.of("lumen", "custom"), SoundCategory.MASTER, SoundInstance.createRandom());
            pcm = p; volume = .01f; relative = true; attenuationType = AttenuationType.NONE;
        }
        @Override public boolean isDone() { return done; }
        @Override public void tick() {
            age++;
            volume += Math.max(-.02f, Math.min(.05f, target - volume));
            if (target <= 0 && volume <= .01f) done = true;
        }
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader l, Identifier id, boolean repeat) {
            return CompletableFuture.completedFuture(new AudioStream() {
                private int at;
                @Override public AudioFormat getFormat() { return pcm.format(); }
                @Override public ByteBuffer read(int size) {
                    byte[] d = pcm.data();
                    if (at >= d.length) at = 0;
                    int n = Math.min(size - size % pcm.format().getFrameSize(), d.length - at);
                    ByteBuffer b = BufferUtils.createByteBuffer(n).put(d, at, n).flip();
                    at += n;
                    return b;
                }
                @Override public void close() {}
            });
        }
    }
}
