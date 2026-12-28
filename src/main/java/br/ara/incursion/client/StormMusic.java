package br.ara.incursion.client;

import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

/** Música da tempestade. O áudio vem de um pacote de recursos do próprio jogador. */
class StormMusic extends PositionedSound {
    StormMusic(float soundVolume) {
        super(new ResourceLocation("incursion", "end_of_world"), SoundCategory.MASTER);
        this.volume = soundVolume;
        this.pitch = 1F;
        this.attenuationType = AttenuationType.NONE;
    }
}
