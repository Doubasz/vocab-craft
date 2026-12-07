package com.ferhat.vocabcraft.stats;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpacedRepetitionTest {
	private static final Function<String, String> KEY = word -> "d/" + word;

	@Test
	void boxesMoveLikeLeitner() {
		assertEquals(2, SpacedRepetition.nextBox(0, true), "new word answered right skips box 1");
		assertEquals(1, SpacedRepetition.nextBox(0, false));
		assertEquals(3, SpacedRepetition.nextBox(2, true));
		assertEquals(5, SpacedRepetition.nextBox(5, true), "box 5 is the top");
		assertEquals(1, SpacedRepetition.nextBox(5, false), "a miss always goes back to box 1");
	}

	@Test
	void statsMoveTheBox() {
		PlayerStats stats = new PlayerStats();
		stats.recordCorrect("d/a", "a");
		stats.recordCorrect("d/a", "a");
		assertEquals(3, stats.words.get("d/a").box);
		stats.recordFailure("d/a", "a", true, 1, 0);
		assertEquals(1, stats.words.get("d/a").box);
		stats.recordSkip("d/a");
		assertEquals(1, stats.words.get("d/a").box, "skipping doesn't change the box");
		assertEquals("d/a", stats.lastWord);
	}

	@Test
	void lowBoxesWeighMore() {
		assertTrue(SpacedRepetition.weight(word(1)) > SpacedRepetition.weight(word(3)));
		assertEquals(16 * SpacedRepetition.weight(word(5)), SpacedRepetition.weight(word(1)));
		assertEquals(SpacedRepetition.UNSEEN_WEIGHT, SpacedRepetition.weight(null));
	}

	@Test
	void oldFilesWithoutBoxCountAsBoxOne() {
		PlayerStats.WordStats old = word(0);
		assertEquals(1, SpacedRepetition.effectiveBox(old));
		assertEquals(SpacedRepetition.weight(word(1)), SpacedRepetition.weight(old));
	}

	@Test
	void missedWordComesBackFarMoreOftenThanMasteredOne() {
		Map<String, PlayerStats.WordStats> stats = new HashMap<>();
		stats.put("d/missed", word(1));
		stats.put("d/mastered", word(5));
		Random random = new Random(42);
		int missed = 0;
		for (int i = 0; i < 10_000; i++) {
			if (SpacedRepetition.pick(List.of("missed", "mastered"), KEY, stats, 100, null, random).orElseThrow()
					.equals("missed")) {
				missed++;
			}
		}
		// Expected 16/17 ≈ 94%
		assertTrue(missed > 9_100 && missed < 9_700, "missed picked " + missed + " times out of 10000");
	}

	@Test
	void reviewPercentSplitsSeenAndNewWords() {
		Map<String, PlayerStats.WordStats> stats = new HashMap<>();
		stats.put("d/seen", word(3));
		Random random = new Random(7);
		int seen = 0;
		for (int i = 0; i < 10_000; i++) {
			if (SpacedRepetition.pick(List.of("seen", "new1", "new2"), KEY, stats, 40, null, random).orElseThrow()
					.equals("seen")) {
				seen++;
			}
		}
		assertTrue(seen > 3_700 && seen < 4_300, "seen picked " + seen + " times out of 10000");
	}

	@Test
	void fallsBackWhenAPoolIsEmpty() {
		Random random = new Random(1);
		Map<String, PlayerStats.WordStats> none = Map.of();
		assertEquals("new", SpacedRepetition.pick(List.of("new"), KEY, none, 100, null, random).orElseThrow(),
				"review asked but nothing seen yet → new word");
		Map<String, PlayerStats.WordStats> all = Map.of("d/old", word(2));
		assertEquals("old", SpacedRepetition.pick(List.of("old"), KEY, all, 0, null, random).orElseThrow(),
				"new word asked but all seen → review");
		assertTrue(SpacedRepetition.pick(List.<String>of(), KEY, none, 40, null, random).isEmpty());
	}

	@Test
	void neverTheSameWordTwiceInARow() {
		Random random = new Random(3);
		Map<String, PlayerStats.WordStats> stats = Map.of("d/a", word(1), "d/b", word(5));
		for (int i = 0; i < 200; i++) {
			assertNotEquals("a", SpacedRepetition.pick(List.of("a", "b"), KEY, stats, 100, "d/a", random).orElseThrow());
		}
		assertEquals("a", SpacedRepetition.pick(List.of("a"), KEY, stats, 100, "d/a", random).orElseThrow(),
				"unless it is the only word");
	}

	@Test
	void boxCountsOnlyCountSeenWords() {
		PlayerStats stats = new PlayerStats();
		stats.recordFailure("d/a", "a", false, 1, 0);
		stats.recordCorrect("d/b", "b");
		stats.words.put("d/unseen", new PlayerStats.WordStats());
		assertArrayEquals(new int[]{1, 1, 0, 0, 0}, stats.boxCounts());
	}

	private static PlayerStats.WordStats word(int box) {
		PlayerStats.WordStats stats = new PlayerStats.WordStats();
		stats.box = box;
		stats.correct = 1;
		return stats;
	}
}
