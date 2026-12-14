package com.ferhat.vocabcraft.language;

import com.ferhat.vocabcraft.text.AnswerMatcher;
import com.ferhat.vocabcraft.vocab.Term;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Japanese: answers in romaji, hiragana, katakana or kanji, compared by {@link AnswerMatcher}
 * (long vowels, は/わ, shinbun/shimbun…).
 */
final class JapaneseLanguage implements Language {
	/** Leading consonants and the first vowel of a romaji word: "ta", "shi", "kyo", "a". */
	private static final Pattern FIRST_SYLLABLE = Pattern.compile("[^aeiou]*[aeiou]");
	private static final Pattern KANA_ONLY = Pattern.compile("^[\\u3040-\\u30ffー]+$");

	@Override
	public String code() {
		return Languages.JAPANESE_CODE;
	}

	@Override
	public String name() {
		return "Japanese";
	}

	@Override
	public boolean matches(String input, Collection<String> forms) {
		return AnswerMatcher.matchesJapanese(input, forms);
	}

	/** Reading, kanji and every alternative: taberu, たべる, タベル, 食べる. */
	@Override
	public List<String> answerForms(Term term) {
		List<String> forms = readingForms(term);
		forms.add(term.written());
		forms.addAll(term.alternatives());
		return forms;
	}

	/** Romaji, kana and kana-only alternatives (いく, ゆく). */
	@Override
	public List<String> readingForms(Term term) {
		List<String> forms = new ArrayList<>(term.romanization());
		if (term.reading() != null) {
			forms.add(term.reading());
		}
		term.alternatives().stream().filter(alt -> KANA_ONLY.matcher(alt).matches()).forEach(forms::add);
		return forms;
	}

	@Override
	public String display(Term term, boolean withReading) {
		boolean kanaOnly = term.reading() == null || term.reading().equals(term.written());
		return withReading && !kanaOnly ? term.written() + " (" + term.reading() + ")" : term.written();
	}

	@Override
	public String romanization(Term term) {
		return term.romanization().getFirst();
	}

	/** The first syllable of the romaji: "taberu" → "ta____". */
	@Override
	public String hint(Term term) {
		String romaji = term.romanization().getFirst();
		Matcher syllable = FIRST_SYLLABLE.matcher(romaji);
		int shown = syllable.lookingAt() ? syllable.end() : 1;
		return Language.mask(romaji, index -> index < shown);
	}

	@Override
	public String key(String form) {
		return AnswerMatcher.normalizeJapaneseKey(form);
	}
}
