package com.ferhat.vocabcraft.stats;

import com.ferhat.vocabcraft.stats.SpacedRepetition.Level;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressiveDifficultyTest {
	private static final Function<String, String> KEY = word -> "d/" + word;
	private static final List<String> EASY = IntStream.range(0, 20).mapToObj(i -> "easy" + i).toList();
	private static final List<String> HARD = List.of("hard0", "hard1", "hard2");

	private static void seen(Map<String, PlayerStats.WordStats> stats, String word, int box) {
		PlayerStats.WordStats wordStats = new PlayerStats.WordStats();
		wordStats.correct = 1;
		wordStats.box = box;
		stats.put(KEY.apply(word), wordStats);
	}

	private static String pick(List<Level<String>> levels, Map<String, PlayerStats.WordStats> stats, int limit, Random random) {
		return SpacedRepetition.pickProgressive(levels, KEY, stats, 0, limit, null, random).orElseThrow();
	}

	@Test
	void newWordsComeInOrderFromTheEasiestLevel() {
		List<Level<String>> levels = List.of(new Level<>(EASY, true), new Level<>(HARD, true));
		Random random = new Random(1);
		Set<String> firstFive = Set.copyOf(EASY.subList(0, SpacedRepetition.NEW_WORD_WINDOW));
		for (int i = 0; i < 200; i++) {
			assertTrue(firstFive.contains(pick(levels, new HashMap<>(), 15, random)));
		}
	}

	@Test
	void harderLevelOnlyAfterEveryEasyWordWasSeen() {
		List<Level<String>> levels = List.of(new Level<>(EASY, true), new Level<>(HARD, true));
		Map<String, PlayerStats.WordStats> stats = new HashMap<>();
		EASY.subList(0, 19).forEach(word -> seen(stats, word, 5));
		assertEquals("easy19", pick(levels, stats, 15, new Random(2)), "the last easy word first");
		seen(stats, "easy19", 5);
		assertTrue(HARD.contains(pick(levels, stats, 15, new Random(3))));
	}

	@Test
	void unorderedLevelGivesAnyUnseenWord() {
		List<Level<String>> levels = List.of(new Level<>(EASY, false));
		Random random = new Random(4);
		boolean late = false;
		for (int i = 0; i < 200; i++) {
			late |= EASY.indexOf(pick(levels, new HashMap<>(), 15, random)) >= SpacedRepetition.NEW_WORD_WINDOW;
		}
		assertTrue(late);
	}

	@Test
	void noNewWordWhileLearningTooMany() {
		List<Level<String>> levels = List.of(new Level<>(EASY, true));
		Map<String, PlayerStats.WordStats> stats = new HashMap<>();
		seen(stats, "easy0", 1);
		seen(stats, "easy1", 2);
		seen(stats, "easy2", 1);
		Set<String> learning = Set.of("easy0", "easy1", "easy2");
		Random random = new Random(5);
		for (int i = 0; i < 200; i++) {
			assertTrue(learning.contains(pick(levels, stats, 3, random)), "limit 3 reached: review only");
		}
		// Once one of them is known well (box 3+), new words come again
		seen(stats, "easy1", 3);
		boolean fresh = false;
		for (int i = 0; i < 200; i++) {
			fresh |= !Set.of("easy0", "easy1", "easy2").contains(pick(levels, stats, 3, random));
		}
		assertTrue(fresh);
	}

	@Test
	void everythingSeenMeansReview() {
		Map<String, PlayerStats.WordStats> stats = new HashMap<>();
		HARD.forEach(word -> seen(stats, word, 4));
		assertTrue(HARD.contains(pick(List.of(new Level<>(HARD, true)), stats, 15, new Random(6))));
		assertTrue(SpacedRepetition.pickProgressive(List.<Level<String>>of(), KEY, stats, 40, 15, null, new Random(7)).isEmpty());
	}
}
