package dev.chaossuper.mixin.client;

import dev.chaossuper.client.CustomThemes;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.client.sound.RepeatingAudioStream;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Streams custom Super themes straight from config/chaossuper/themes instead of the resource packs. */
@Mixin(SoundLoader.class)
public class SoundLoaderMixin {
    @Inject(method = "loadStreamed", at = @At("HEAD"), cancellable = true)
    private void chaossuper$customTheme(Identifier id, boolean repeatInstantly, CallbackInfoReturnable<CompletableFuture<AudioStream>> cir) {
        if (!id.getNamespace().equals("chaossuper") || !id.getPath().startsWith("sounds/customtheme/")) return;
        String name = CustomThemes.decode(id.getPath().substring("sounds/customtheme/".length()).replace(".ogg", ""));
        if (!CustomThemes.has(name)) return;
        cir.setReturnValue(CompletableFuture.supplyAsync(() -> {
            try {
                InputStream in = new BufferedInputStream(Files.newInputStream(CustomThemes.file(name)));
                return repeatInstantly ? new RepeatingAudioStream(OggAudioStream::new, in) : new OggAudioStream(in);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, Util.getMainWorkerExecutor()));
    }
}
