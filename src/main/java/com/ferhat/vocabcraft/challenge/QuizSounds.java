package com.ferhat.vocabcraft.challenge;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Quiz sounds, played by the server to the quizzed player only, so they also work for players without the mod.
 * They use the UI sound category: each player can turn them down with the "Interface" volume slider.
 */
public final class QuizSounds {
	/** Seconds left at which a countdown tick plays. */
	public static final int COUNTDOWN_SECONDS = 3;

	private QuizSounds() {
	}

	public static void start(ServerPlayer player) {
		play(player, SoundEvents.NOTE_BLOCK_BELL, 1.0F, 1.0F);
	}

	public static void countdown(ServerPlayer player) {
		play(player, SoundEvents.NOTE_BLOCK_HAT, 0.8F, 1.6F);
	}

	public static void correct(ServerPlayer player) {
		play(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_LEVELUP), 0.7F, 1.4F);
	}

	/** A streak milestone: replaces the normal correct sound. */
	public static void streak(ServerPlayer player) {
		play(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE), 0.6F, 1.0F);
	}

	public static void wrong(ServerPlayer player, boolean itemLost) {
		play(player, SoundEvents.NOTE_BLOCK_BASS, 1.0F, 0.5F);
		if (itemLost) {
			play(player, SoundEvents.ITEM_BREAK, 0.8F, 0.9F);
		}
	}

	private static void play(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
		player.connection.send(new ClientboundSoundPacket(sound, SoundSource.UI,
				player.getX(), player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
	}
}
