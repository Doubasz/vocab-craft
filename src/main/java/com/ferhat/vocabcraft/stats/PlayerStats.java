package com.ferhat.vocabcraft.stats;

import com.ferhat.vocabcraft.language.LanguagePair;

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
	/** Hints shown. */
	public int hintsUsed;
	public int streak;
	public int bestStreak;
	public int heartsLost;
	public int itemsLost;
	/** The player's own language and the one they learn ("en", "ja"…); {@code null} = the server's default. */
	public String knownLanguage;
	public String targetLanguage;
	/** Key of the last word asked, so the same word never comes twice in a row. */
	public String lastWord;
	/** Per word, keyed by {@code Challenge.wordKey()}: "jlpt_n5/食べる|たべる", "items/minecraft:bread". */
	public Map<String, WordStats> words = new HashMap<>();

	/** The player's languages, or {@code serverDefault} if they haven't chosen (or chose an unsupported pair). */
	public LanguagePair languagePair(LanguagePair serverDefault) {
		if (knownLanguage == null || targetLanguage == null) {
			return serverDefault;
		}
		LanguagePair pair = LanguagePair.of(knownLanguage, targetLanguage);
		boolean valid = pair.known().code().equals(knownLanguage) && pair.target().code().equals(targetLanguage);
		return valid ? pair : serverDefault;
	}

	/** Sets the player's languages; {@code null} goes back to the server's default. */
	public void setLanguagePair(LanguagePair pair) {
		knownLanguage = pair == null ? null : pair.known().code();
		targetLanguage = pair == null ? null : pair.target().code();
	}

	public static final class WordStats {
		/** How the word is shown in /vocabcraft stats, e.g. "食べる = taberu / to eat". */
		public String label;
		public int correct;
		public int wrong;
		/** Leitner box: 1 (to relearn) to 5 (mastered); 0 in files from before spaced repetition. */
		public int box;

		public int asked() {
			return correct + wrong;
		}
	}

	/** A missed word, for the "most missed" list. */
	public record Missed(String key, String label, int wrong, int asked) {
	}

	public void recordCorrect(String wordKey, String label) {
		recordCorrect(wordKey, label, false);
	}

	/**
	 * A right answer. The streak continues either way; with a hint the word doesn't move up a box,
	 * since it wasn't fully known (a new word goes to box 1).
	 */
	public void recordCorrect(String wordKey, String label, boolean hinted) {
		correct++;
		streak++;
		bestStreak = Math.max(bestStreak, streak);
		WordStats word = word(wordKey, label);
		word.correct++;
		word.box = hinted ? Math.max(word.box, 1) : SpacedRepetition.nextBox(word.box, true);
	}

	public void recordHint() {
		hintsUsed++;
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
		WordStats word = word(wordKey, label);
		word.wrong++;
		word.box = SpacedRepetition.nextBox(word.box, false);
	}

	/** Skipped with /vocabcraft skip: no penalty, the streak and the word's box are kept. */
	public void recordSkip(String wordKey) {
		skipped++;
		lastWord = wordKey;
	}

	/** Number of seen words in each Leitner box: index 0 = box 1 … index 4 = box 5. */
	public int[] boxCounts() {
		int[] counts = new int[SpacedRepetition.MAX_BOX];
		for (WordStats word : words.values()) {
			if (word.asked() > 0) {
				counts[SpacedRepetition.effectiveBox(word) - 1]++;
			}
		}
		return counts;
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
		lastWord = key;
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
