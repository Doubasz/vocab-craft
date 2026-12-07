package com.ferhat.vocabcraft.reward;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Gives a {@link StreakReward} to the player as status effects. */
public final class StreakRewards {
	private static final int REGENERATION_TICKS = 5 * 20;
	private static final int ABSORPTION_TICKS = 30 * 20;

	private StreakRewards() {
	}

	public static void give(ServerPlayer player, StreakReward reward) {
		switch (reward.tier()) {
			// Regeneration I heals 1 HP every 2.5 s, Regeneration II every 1.25 s
			case SMALL -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_TICKS, 0));
			case MEDIUM -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_TICKS, 1));
			case BIG -> {
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_TICKS, 1));
				player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ABSORPTION_TICKS, 0));
			}
		}
	}
}
