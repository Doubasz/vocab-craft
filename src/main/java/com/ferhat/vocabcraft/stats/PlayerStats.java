package com.ferhat.vocabcraft.stats;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One player's results in one world. Saved as JSON by {@link PlayerStatsStore}; field names are the JSON keys.
 */
public final class PlayerStats {
	public int correct;
	/** Wrong answers (not counting timeouts). */
	public int wrong;
	public int timeouts;
	public int skipped;
	public int streak;
	public int bestStreak;
	public int heartsLost;
	public int itemsLost;
	/** Per word, keyed by {@code Challenge.wordKey()}: "jlpt_n5/食べる|たべる", "items/minecraft:bread". */
	public Map<String, WordStats> words = new HashMap<>();

	public static final class WordStats {
		/** How the word is shown in /vocabcraft stats, e.g. "食べる = taberu / to eat". */
		public String label;
		public int correct;
		public int wrong;

		public int asked() {
			return correct + wrong;
		}
	}

	/** A missed word, for the "most missed" list. */
	public record Missed(String key, String label, int wrong, int asked) {
	}

	public void recordCorrect(String wordKey, String label) {
		correct++;
		streak++;
		bestStreak = Math.max(bestStreak, streak);
		word(wordKey, label).correct++;
	}

	/** A wrong answer or a timeout, with what it cost. */
	public void recordFailure(String wordKey, String label, boolean timeout, int hearts, int items) {
		if (timeout) {
			timeouts++;
		} else {
			wrong++;
		}
		streak = 0;
		heartsLost += hearts;
		itemsLost += items;
		word(wordKey, label).wrong++;
	}

	/** Skipped with /vocabcraft skip: no penalty, the streak is kept, the word doesn't count. */
	public void recordSkip() {
		skipped++;
	}

	/** Challenges answered or timed out. */
	public int answered() {
		return correct + wrong + timeouts;
	}

	/** Share of correct answers, 0–100; 0 when nothing was answered yet. */
	public int accuracyPercent() {
		int answered = answered();
		return answered == 0 ? 0 : Math.round(100F * correct / answered);
	}

	/** Words missed at least once, most missed first (then lowest success rate). */
	public List<Missed> mostMissed(int limit) {
		return words.entrySet().stream()
				.filter(entry -> entry.getValue().wrong > 0)
				.map(entry -> new Missed(entry.getKey(), entry.getValue().label, entry.getValue().wrong,
						entry.getValue().asked()))
				.sorted(Comparator.comparingInt(Missed::wrong).reversed()
						.thenComparing(missed -> (double) missed.wrong() / missed.asked(), Comparator.reverseOrder())
						.thenComparing(Missed::key))
				.limit(limit)
				.toList();
	}

	private WordStats word(String key, String label) {
		WordStats stats = words.computeIfAbsent(key, k -> new WordStats());
		stats.label = label;
		return stats;
	}

	/** Fixes nulls left by a hand-edited or older file. */
	void sanitize() {
		if (words == null) {
			words = new HashMap<>();
		}
		words.values().removeIf(word -> word == null);
	}
}
