package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.text.AnswerMatcher;
import com.ferhat.vocabcraft.vocab.VocabEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An active challenge for one player.
 *
 * @param deadlineTick last server tick on which an answer is still accepted
 * @param showKana     show the kana reading next to kanji
 * @param type         vocab, item or mob challenge
 * @param itemTarget   the inventory item at stake (item challenges only), else {@code null}
 * @param synonyms     other words with the same meaning, also accepted in EN→JP (青い for "blue" → 青)
 * @param wordKey      stable key for per-word stats: "&lt;deck id&gt;/&lt;word id&gt;", or "items/&lt;item id&gt;"
 */
public record Challenge(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana,
						ChallengeType type, ItemTarget itemTarget, List<VocabEntry> synonyms, String wordKey) {
	/** Deck id used in {@link #wordKey()} for item challenges. */
	public static final String ITEMS_KEY = "items";
	/** Deck id used in {@link #wordKey()} for mob challenges. */
	public static final String MOBS_KEY = "mobs";

	/** Leading consonants and the first vowel of a romaji word: "ta", "shi", "kyo", "a". */
	private static final Pattern FIRST_SYLLABLE = Pattern.compile("[^aeiou]*[aeiou]");
	/** Notes in parentheses: "(my) older sister (humble)". */
	private static final Pattern NOTES = Pattern.compile("\\s*\\([^)]*\\)");
	private static final Pattern KANA_ONLY = Pattern.compile("^[\\u3040-\\u30ffー]+$");

	public Challenge {
		synonyms = synonyms == null ? List.of() : List.copyOf(synonyms);
	}

	public static Challenge vocab(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana) {
		return vocab(entry, direction, deadlineTick, showKana, List.of());
	}

	public static Challenge vocab(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana,
								  List<VocabEntry> synonyms) {
		return vocab("unknown", entry, direction, deadlineTick, showKana, synonyms);
	}

	public static Challenge vocab(String deckId, VocabEntry entry, Direction direction, long deadlineTick,
								  boolean showKana, List<VocabEntry> synonyms) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.VOCAB, null, synonyms,
				wordKey(deckId, entry));
	}

	public static Challenge item(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana,
								 ItemTarget itemTarget) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.ITEM, itemTarget, List.of(),
				wordKey(ITEMS_KEY, entry));
	}

	/** A mob challenge; the mob itself is only needed when the challenge starts (to make it glow). */
	public static Challenge mob(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.MOB, null, List.of(),
				wordKey(MOBS_KEY, entry));
	}

	/** Stats key of a word: "jlpt_n5/食べる|たべる", or "items/minecraft:bread" for an item. */
	public static String wordKey(String deckId, VocabEntry entry) {
		return deckId + "/" + entry.id();
	}

	/** What the player is shown. */
	public String prompt() {
		return switch (direction) {
			case EN_TO_JP -> entry.en().getFirst();
			case JP_TO_EN -> entry.japaneseDisplay(showKana);
		};
	}

	/** The reading of a word: romaji, kana and kana-only alternatives (いく, ゆく). */
	static List<String> readingForms(VocabEntry word) {
		List<String> forms = new ArrayList<>(word.romaji());
		forms.add(word.kana());
		word.alternatives().stream().filter(alt -> KANA_ONLY.matcher(alt).matches()).forEach(forms::add);
		return forms;
	}

	/** Every Japanese spelling of a word: reading, kanji and all alternatives. */
	static List<String> japaneseForms(VocabEntry word) {
		List<String> forms = readingForms(word);
		if (word.kanji() != null) {
			forms.add(word.kanji());
		}
		forms.addAll(word.alternatives());
		return forms;
	}

	/**
	 * EN→JP: any Japanese spelling (taberu, たべる, タベル, 食べる) of the word or of a synonym.
	 * JP→EN: the English meaning, or the reading in romaji or kana (食べる → "to eat", "eat" or "taberu").
	 * Not the kanji, which would just be copying the prompt.
	 */
	public boolean isCorrect(String answer) {
		return switch (direction) {
			case EN_TO_JP -> {
				List<String> forms = japaneseForms(entry);
				synonyms.forEach(synonym -> forms.addAll(japaneseForms(synonym)));
				yield AnswerMatcher.matchesJapanese(answer, forms);
			}
			case JP_TO_EN -> AnswerMatcher.matchesEnglish(answer, entry.en())
					|| AnswerMatcher.matchesJapanese(answer, readingForms(entry));
		};
	}

	/**
	 * A hint that helps without giving the answer away:
	 * EN→JP the first syllable of the romaji ("taberu" → "ta____"),
	 * JP→EN the first letter of each English word ("to eat" → "t_ e__"). Never the reading, which is itself
	 * an accepted answer in JP→EN. If that would show the whole answer (絵 = "e"), only its length is shown.
	 */
	public String hint() {
		return switch (direction) {
			case EN_TO_JP -> {
				String romaji = entry.romaji().getFirst();
				Matcher syllable = FIRST_SYLLABLE.matcher(romaji);
				int shown = syllable.lookingAt() ? syllable.end() : 1;
				yield mask(romaji, index -> index < shown);
			}
			case JP_TO_EN -> {
				String meaning = NOTES.matcher(entry.en().getFirst()).replaceAll("").strip();
				yield mask(meaning, index -> index == 0 || !Character.isLetterOrDigit(meaning.charAt(index - 1)));
			}
		};
	}

	/** Replaces hidden letters with "_"; spaces and punctuation stay. Hides everything if nothing would be hidden. */
	private static String mask(String text, IntPredicate visible) {
		StringBuilder hint = new StringBuilder();
		boolean hidden = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (Character.isLetterOrDigit(c) && !visible.test(i)) {
				hint.append('_');
				hidden = true;
			} else {
				hint.append(c);
			}
		}
		return hidden ? hint.toString() : text.replaceAll("[\\p{L}\\p{N}]", "_");
	}

	/** Full answer shown after the challenge, e.g. "食べる = taberu / to eat". */
	public String solution() {
		return entry.japaneseDisplay(showKana) + " = " + entry.romaji().getFirst() + " / " + entry.en().getFirst();
	}
}
