package com.ferhat.vocabcraft.stats;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Leitner spaced repetition. Every word a player has seen sits in a box from 1 to 5:
 * a wrong answer sends it back to box 1, a right answer moves it up one box.
 * Words in low boxes come back more often: box 1 is picked 16 times more often than box 5.
 */
public final class SpacedRepetition {
	public static final int MAX_BOX = 5;
	/** Pick weight for boxes 1 to 5. */
	private static final double[] BOX_WEIGHTS = {16, 8, 4, 2, 1};
	/** Weight of a word never seen, when new and seen words are mixed (items in the inventory). */
	public static final double UNSEEN_WEIGHT = 4;

	private SpacedRepetition() {
	}

	/** Box after an answer. A new word (box 0) answered right goes to box 2, like a card that passed box 1. */
	public static int nextBox(int box, boolean correct) {
		return correct ? Math.min(MAX_BOX, Math.max(box, 1) + 1) : 1;
	}

	/** Pick weight of a word, from its stats (null = never seen). */
	public static double weight(PlayerStats.WordStats stats) {
		if (stats == null || stats.asked() == 0) {
			return UNSEEN_WEIGHT;
		}
		return BOX_WEIGHTS[effectiveBox(stats) - 1];
	}

	/** Box 1–5 of a seen word; files from before spaced repetition have box 0, treated as box 1. */
	public static int effectiveBox(PlayerStats.WordStats stats) {
		return Math.clamp(stats.box, 1, MAX_BOX);
	}

	/**
	 * Picks a word: with {@code reviewPercent}% chance a seen word, weighted by box, otherwise a new word.
	 * Falls back to the other pool when one is empty. {@code exclude} (the last word asked) is never picked
	 * unless it is the only word.
	 *
	 * @param keyOf the stats key of a word
	 */
	public static <T> Optional<T> pick(List<T> words, Function<T, String> keyOf, Map<String, PlayerStats.WordStats> stats,
									   int reviewPercent, String exclude, RandomGenerator random) {
		List<T> seen = new ArrayList<>();
		List<T> unseen = new ArrayList<>();
		for (T word : words) {
			String key = keyOf.apply(word);
			if (words.size() > 1 && key.equals(exclude)) {
				continue;
			}
			PlayerStats.WordStats wordStats = stats.get(key);
			(wordStats != null && wordStats.asked() > 0 ? seen : unseen).add(word);
		}
		if (seen.isEmpty() && unseen.isEmpty()) {
			return Optional.empty();
		}
		boolean review = unseen.isEmpty() || (!seen.isEmpty() && random.nextInt(100) < reviewPercent);
		if (!review) {
			return Optional.of(unseen.get(random.nextInt(unseen.size())));
		}
		return weighted(seen, word -> weight(stats.get(keyOf.apply(word))), random);
	}

	/** How many of the next unseen words of an ordered level a new word is drawn from (a little variety). */
	public static final int NEW_WORD_WINDOW = 5;
	/** Highest box of a word still being learned, for the new-word limit. */
	public static final int LEARNING_BOX = 2;

	/**
	 * A group of words introduced together, e.g. one deck.
	 *
	 * @param ordered the words go from easiest to hardest: new words are taken in that order
	 */
	public record Level<T>(List<T> words, boolean ordered) {
	}

	/**
	 * Incremental difficulty: like {@link #pick}, but new words come from the first level that still has unseen
	 * words (the next few in order for an ordered level), and no new word comes while the player is still learning
	 * {@code newWordLimit} or more words (box 1 or 2): those are reviewed first.
	 */
	public static <T> Optional<T> pickProgressive(List<Level<T>> levels, Function<T, String> keyOf,
												  Map<String, PlayerStats.WordStats> stats, int reviewPercent,
												  int newWordLimit, String exclude, RandomGenerator random) {
		int total = levels.stream().mapToInt(level -> level.words().size()).sum();
		List<T> seen = new ArrayList<>();
		List<T> next = List.of();
		int learning = 0;
		for (Level<T> level : levels) {
			List<T> unseen = new ArrayList<>();
			for (T word : level.words()) {
				String key = keyOf.apply(word);
				if (total > 1 && key.equals(exclude)) {
					continue;
				}
				PlayerStats.WordStats wordStats = stats.get(key);
				if (wordStats != null && wordStats.asked() > 0) {
					seen.add(word);
					if (effectiveBox(wordStats) <= LEARNING_BOX) {
						learning++;
					}
				} else if (next.isEmpty()) {
					unseen.add(word);
				}
			}
			if (next.isEmpty() && !unseen.isEmpty()) {
				next = level.ordered() ? unseen.subList(0, Math.min(NEW_WORD_WINDOW, unseen.size())) : unseen;
			}
		}
		boolean canAddWord = !next.isEmpty() && learning < newWordLimit;
		boolean review = !seen.isEmpty() && (!canAddWord || random.nextInt(100) < reviewPercent);
		if (review) {
			return weighted(seen, word -> weight(stats.get(keyOf.apply(word))), random);
		}
		return next.isEmpty() ? Optional.empty() : Optional.of(next.get(random.nextInt(next.size())));
	}

	/** Picks one item with probability proportional to its weight. */
	public static <T> Optional<T> weighted(List<T> items, Function<T, Double> weightOf, RandomGenerator random) {
		if (items.isEmpty()) {
			return Optional.empty();
		}
		double total = 0;
		for (T item : items) {
			total += weightOf.apply(item);
		}
		double roll = random.nextDouble() * total;
		for (T item : items) {
			roll -= weightOf.apply(item);
			if (roll < 0) {
				return Optional.of(item);
			}
		}
		return Optional.of(items.getLast());
	}
}
