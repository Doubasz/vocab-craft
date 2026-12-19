package com.ferhat.vocabcraft.reward;

import java.util.Optional;

/**
 * Reward for a streak of right answers: every {@code every} in a row (5, 10, 15…) is a milestone,
 * and the reward grows with the milestone. Pure logic; {@link StreakRewards} applies it to the player.
 *
 * @param streak the streak that reached the milestone
 * @param tier   how big the reward is
 */
public record StreakReward(int streak, Tier tier) {
	public enum Tier {
		/** First milestone (5): Regeneration I for 5 s, about one heart. */
		SMALL,
		/** Second milestone (10): Regeneration II for 5 s, about two hearts. */
		MEDIUM,
		/** Every milestone after that (15, 20…): Regeneration II and two absorption hearts for 30 s. */
		BIG;

		/** Key of the description in the lang files: "Regeneration (5s)"… */
		public String messageKey() {
			return "vocabcraft.reward." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** The reward for reaching {@code streak}, if it is a milestone. */
	public static Optional<StreakReward> forStreak(int streak, int every) {
		if (every <= 0 || streak <= 0 || streak % every != 0) {
			return Optional.empty();
		}
		int milestone = streak / every;
		Tier tier = milestone == 1 ? Tier.SMALL : milestone == 2 ? Tier.MEDIUM : Tier.BIG;
		return Optional.of(new StreakReward(streak, tier));
	}
}
