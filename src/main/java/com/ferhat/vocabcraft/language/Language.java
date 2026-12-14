package com.ferhat.vocabcraft.language;

import com.ferhat.vocabcraft.vocab.Term;

import java.util.Collection;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Everything that depends on the language of a word: how answers are compared, what is accepted, how a
 * word is shown and how a hint is made. One instance per language, see {@link Languages}.
 */
public interface Language {
	/** ISO 639-1 code: "ja", "en", "fr", "es", "de". Used in deck files, the config and word keys. */
	String code();

	/** English name, used in English UI text: "Japanese". */
	String name();

	/** True if the typed answer matches one of the accepted forms, compared by this language's rules. */
	boolean matches(String input, Collection<String> forms);

	/** Everything accepted when answering with this term: spellings, meanings, readings. */
	List<String> answerForms(Term term);

	/**
	 * The forms that only spell out how the term is read (Japanese: romaji and kana). When the player is shown
	 * the term and must translate it, typing its reading is accepted too: it proves they can read it.
	 */
	default List<String> readingForms(Term term) {
		return List.of();
	}

	/** How the term is shown. {@code withReading}: add the reading if the script needs one ("猫 (ねこ)"). */
	default String display(Term term, boolean withReading) {
		return term.written();
	}

	/** The main romanized spelling ("neko"), or {@code null} for languages written in Latin letters. */
	default String romanization(Term term) {
		return null;
	}

	/** A hint toward answering with this term that does not give it away ("ne__", "c__"). */
	String hint(Term term);

	/** Comparison key of a form, so words with the same meaning are found ("to eat" and "eat" are equal). */
	String key(String form);

	/**
	 * Replaces hidden letters with "_"; spaces and punctuation stay. Hides everything if nothing would be hidden,
	 * so a one-letter answer is not shown as is.
	 */
	static String mask(String text, IntPredicate visible) {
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
}
