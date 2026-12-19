package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.language.Language;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.language.Languages;
import com.ferhat.vocabcraft.vocab.Term;
import com.ferhat.vocabcraft.vocab.VocabEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An active challenge for one player.
 *
 * @param direction    translate into the language being learned, or out of it
 * @param deadlineTick last server tick on which an answer is still accepted
 * @param showKana     show the reading next to words that need one (kanji)
 * @param type         vocab, item or mob challenge
 * @param itemTarget   the inventory item at stake (item challenges only), else {@code null}
 * @param synonyms     other words with the same prompt, whose answers are accepted too
 *                     (青い for "blue" → 青; "large" for 大きい → "big")
 * @param wordKey      stable key for per-word stats, see {@link #wordKey(String, VocabEntry, LanguagePair)}
 * @param pair         the player's language and the one they learn; the word has a term in both
 */
public record Challenge(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana,
						ChallengeType type, ItemTarget itemTarget, List<VocabEntry> synonyms, String wordKey,
						LanguagePair pair) {
	/** Deck id used in {@link #wordKey()} for item challenges. */
	public static final String ITEMS_KEY = "items";
	/** Deck id used in {@link #wordKey()} for mob challenges. */
	public static final String MOBS_KEY = "mobs";

	public Challenge {
		synonyms = synonyms == null ? List.of() : List.copyOf(synonyms);
		Objects.requireNonNull(pair, "pair");
		if (!entry.has(pair.known().code(), pair.target().code())) {
			throw new IllegalArgumentException("word " + entry.id() + " is not in both languages of " + pair);
		}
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
		return vocab(LanguagePair.DEFAULT, deckId, entry, direction, deadlineTick, showKana, synonyms);
	}

	public static Challenge vocab(LanguagePair pair, String deckId, VocabEntry entry, Direction direction,
								  long deadlineTick, boolean showKana, List<VocabEntry> synonyms) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.VOCAB, null, synonyms,
				wordKey(deckId, entry, pair), pair);
	}

	public static Challenge item(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana,
								 ItemTarget itemTarget) {
		return item(LanguagePair.DEFAULT, entry, direction, deadlineTick, showKana, itemTarget);
	}

	public static Challenge item(LanguagePair pair, VocabEntry entry, Direction direction, long deadlineTick,
								 boolean showKana, ItemTarget itemTarget) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.ITEM, itemTarget, List.of(),
				wordKey(ITEMS_KEY, entry, pair), pair);
	}

	/** A mob challenge; the mob itself is only needed when the challenge starts (to make it glow). */
	public static Challenge mob(VocabEntry entry, Direction direction, long deadlineTick, boolean showKana) {
		return mob(LanguagePair.DEFAULT, entry, direction, deadlineTick, showKana);
	}

	public static Challenge mob(LanguagePair pair, VocabEntry entry, Direction direction, long deadlineTick,
								boolean showKana) {
		return new Challenge(entry, direction, deadlineTick, showKana, ChallengeType.MOB, null, List.of(),
				wordKey(MOBS_KEY, entry, pair), pair);
	}

	/** Stats key of a word learned in Japanese: "jlpt_n5/食べる|たべる", or "items/minecraft:bread". */
	public static String wordKey(String deckId, VocabEntry entry) {
		return wordKey(deckId, entry, LanguagePair.DEFAULT);
	}

	/**
	 * Stats key of a word: "&lt;deck id&gt;/&lt;word id&gt;", plus "@&lt;language&gt;" when the language learned is not
	 * Japanese ("basic/cat@fr"), so knowing 猫 says nothing about knowing "chat". Keys of Japanese words are the
	 * same as before languages were added, so existing stats are kept.
	 */
	public static String wordKey(String deckId, VocabEntry entry, LanguagePair pair) {
		String key = deckId + "/" + entry.id();
		return pair.target().code().equals(Languages.JAPANESE_CODE) ? key : key + "@" + pair.target().code();
	}

	/** The language the answer must be in. */
	public Language answerLanguage() {
		return direction == Direction.TO_TARGET ? pair.target() : pair.known();
	}

	/** The language of the prompt. */
	public Language promptLanguage() {
		return direction == Direction.TO_TARGET ? pair.known() : pair.target();
	}

	private Term knownTerm() {
		return entry.terms().get(pair.known().code());
	}

	private Term targetTerm() {
		return entry.terms().get(pair.target().code());
	}

	/** What the player is shown. */
	public String prompt() {
		return direction == Direction.TO_TARGET
				? pair.known().display(knownTerm(), showKana)
				: pair.target().display(targetTerm(), showKana);
	}

	/**
	 * To the target: any accepted form of the word or of a synonym (taberu, たべる, 食べる).
	 * From the target: any form in the player's language (also of a synonym), or the reading of the word (食べる → "to eat",
	 * "eat" or "taberu"). Not the written word itself, which would just be copying the prompt.
	 */
	public boolean isCorrect(String answer) {
		Language target = pair.target();
		if (direction == Direction.TO_TARGET) {
			List<String> forms = new ArrayList<>(target.answerForms(targetTerm()));
			synonyms.forEach(synonym -> synonym.term(target.code())
					.ifPresent(term -> forms.addAll(target.answerForms(term))));
			return target.matches(answer, forms);
		}
		Language known = pair.known();
		List<String> forms = new ArrayList<>(known.answerForms(knownTerm()));
		synonyms.forEach(synonym -> synonym.term(known.code()).ifPresent(term -> forms.addAll(known.answerForms(term))));
		return known.matches(answer, forms) || target.matches(answer, target.readingForms(targetTerm()));
	}

	/**
	 * A hint that helps without giving the answer away: the first syllable of the romaji ("ta____") or the
	 * first letter of each word ("t_ e__"). Never the reading, which is itself an accepted answer when
	 * translating from Japanese.
	 */
	public String hint() {
		return direction == Direction.TO_TARGET
				? pair.target().hint(targetTerm())
				: pair.known().hint(knownTerm());
	}

	/** Full answer shown after the challenge: "食べる = taberu / to eat", "chat = cat". */
	public String solution() {
		Language target = pair.target();
		Language known = pair.known();
		String romanization = target.romanization(targetTerm());
		return target.display(targetTerm(), showKana)
				+ (romanization != null ? " = " + romanization + " / " : " = ")
				+ known.display(knownTerm(), showKana);
	}
}
