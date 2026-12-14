package com.ferhat.vocabcraft.language;

import com.ferhat.vocabcraft.vocab.Term;

import java.text.Normalizer;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A language written in Latin letters (English, French, Spanish, German). Answers are compared without case,
 * punctuation, accents ({@code cafe} = {@code café}) or a leading article ({@code chat} = {@code le chat}).
 * German: {@code ß} = {@code ss}, and {@code ä} can be typed {@code a} or {@code ae}.
 */
final class LatinLanguage implements Language {
	private static final Pattern WHITESPACE = Pattern.compile("\\s+");
	/** Apostrophes and hyphens stay: they are part of words (l'eau, week-end). */
	private static final Pattern PUNCTUATION = Pattern.compile("[.,!?;:\"()\\[\\]¡¿«»]");
	private static final Pattern MARKS = Pattern.compile("\\p{M}+");
	/** Notes in parentheses: "(my) older sister (humble)". */
	private static final Pattern NOTES = Pattern.compile("\\s*\\([^)]*\\)");

	private final String code;
	private final String name;
	/** Words ignored at the start of an answer, matched after normalization (no accents, lower case). */
	private final Pattern leadingWords;
	private final boolean umlautSpellings;

	/**
	 * @param leadingWords    regex of the words ignored at the start of an answer, each followed by a space or
	 *                        ending in an apostrophe (articles, "to" for English verbs, reflexive pronouns)
	 * @param umlautSpellings accept ae/oe/ue for ä/ö/ü (German)
	 */
	LatinLanguage(String code, String name, String leadingWords, boolean umlautSpellings) {
		this.code = code;
		this.name = name;
		this.leadingWords = Pattern.compile("^(?:" + leadingWords + ")");
		this.umlautSpellings = umlautSpellings;
	}

	@Override
	public String code() {
		return code;
	}

	@Override
	public String name() {
		return name;
	}

	@Override
	public boolean matches(String input, Collection<String> forms) {
		if (input == null) {
			return false;
		}
		String typed = normalize(input);
		if (typed.isEmpty()) {
			return false;
		}
		for (String form : forms) {
			if (typed.equals(normalize(form)) || typed.equals(normalize(NOTES.matcher(form).replaceAll("")))
					|| umlautSpellings && typed.equals(normalize(expandUmlauts(form)))) {
				return true;
			}
		}
		return false;
	}

	@Override
	public List<String> answerForms(Term term) {
		return term.forms();
	}

	/** The first letter of each word: "to eat" → "t_ e__". */
	@Override
	public String hint(Term term) {
		String text = NOTES.matcher(term.written()).replaceAll("").strip();
		return Language.mask(text, index -> index == 0 || !Character.isLetterOrDigit(text.charAt(index - 1)));
	}

	@Override
	public String key(String form) {
		return normalize(NOTES.matcher(form).replaceAll(""));
	}

	/** Lower case, no accents or punctuation, single spaces, no leading article. */
	String normalize(String s) {
		String text = Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
				.replace('’', '\'').replace("ß", "ss").replace("œ", "oe").replace("æ", "ae");
		text = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
		text = PUNCTUATION.matcher(text).replaceAll(" ");
		text = WHITESPACE.matcher(text.strip()).replaceAll(" ");
		return leadingWords.matcher(text).replaceFirst("").strip();
	}

	private static String expandUmlauts(String s) {
		return s.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
				.replace("Ä", "Ae").replace("Ö", "Oe").replace("Ü", "Ue");
	}
}
