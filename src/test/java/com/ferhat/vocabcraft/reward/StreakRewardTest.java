package com.ferhat.vocabcraft.reward;

import org.junit.jupiter.api.Test;

import static com.ferhat.vocabcraft.reward.StreakReward.Tier.BIG;
import static com.ferhat.vocabcraft.reward.StreakReward.Tier.MEDIUM;
import static com.ferhat.vocabcraft.reward.StreakReward.Tier.SMALL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreakRewardTest {
	@Test
	void onlyMilestonesAreRewarded() {
		for (int streak : new int[]{0, 1, 4, 6, 9, 11, 14}) {
			assertTrue(StreakReward.forStreak(streak, 5).isEmpty(), "no reward at " + streak);
		}
	}

	@Test
	void rewardsGrowWithTheStreak() {
		assertEquals(SMALL, StreakReward.forStreak(5, 5).orElseThrow().tier());
		assertEquals(MEDIUM, StreakReward.forStreak(10, 5).orElseThrow().tier());
		assertEquals(BIG, StreakReward.forStreak(15, 5).orElseThrow().tier());
		assertEquals(BIG, StreakReward.forStreak(50, 5).orElseThrow().tier());
		assertEquals(50, StreakReward.forStreak(50, 5).orElseThrow().streak());
	}

	@Test
	void customInterval() {
		assertEquals(SMALL, StreakReward.forStreak(3, 3).orElseThrow().tier());
		assertEquals(MEDIUM, StreakReward.forStreak(6, 3).orElseThrow().tier());
		assertTrue(StreakReward.forStreak(5, 3).isEmpty());
	}

	@Test
	void invalidIntervalGivesNothing() {
		assertTrue(StreakReward.forStreak(5, 0).isEmpty());
	}
}
