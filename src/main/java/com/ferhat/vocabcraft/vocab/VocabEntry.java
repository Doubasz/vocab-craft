package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.language.Languages;
import com.ferhat.vocabcraft.text.KanaConverter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One word (a concept) with its term in each language it is known in: 猫 / cat / chat / gato / Katze.
 * A challenge needs the word in both the player's language and the language they learn.
 *
 * @param id    stable identifier, e.g. "食べる|たべる"
 * @param terms language code ("ja", "en", "fr", "es", "de") → term, in file order
 */
public record VocabEntry(String id, Map<String, Term> terms) {
	public VocabEntry {
		Objects.requireNonNull(id, "id");
		if (terms == null || terms.isEmpty()) {
			throw new IllegalArgumentException("VocabEntry '" + id + "' needs at least one language");
		}
		terms = Collections.unmodifiableMap(new LinkedHashMap<>(terms));
		Term japanese = terms.get(Languages.JAPANESE_CODE);
		if (japanese != null && (japanese.reading() == null || japanese.romanization().isEmpty())) {
			throw new IllegalArgumentException("VocabEntry '" + id + "' needs a kana reading and romaji");
		}
	}

	/** A Japanese word with its English meanings (the format of the JLPT decks). */
	public VocabEntry(String id, String kanji, String kana, List<String> romaji, List<String> en,
					  List<String> alternatives) {
		this(id, japaneseAndEnglish(id, kanji, kana, romaji, en, alternatives));
	}

	public VocabEntry(String id, String kanji, String kana, List<String> romaji, List<String> en) {
		this(id, kanji, kana, romaji, en, List.of());
	}

	private static Map<String, Term> japaneseAndEnglish(String id, String kanji, String kana, List<String> romaji,
														List<String> en, List<String> alternatives) {
		if (en == null || en.isEmpty()) {
			throw new IllegalArgumentException("VocabEntry '" + id + "' needs at least one English form");
		}
		Map<String, Term> terms = new LinkedHashMap<>();
		terms.put(Languages.JAPANESE_CODE, japanese(kanji, kana, romaji, alternatives));
		terms.put(Languages.ENGLISH_CODE, Term.of(en));
		return terms;
	}

	/**
	 * A word read from a deck or item file: the Japanese fields (if there is a kana reading) and one list of
	 * forms per Latin-script language ("en", "fr", "es", "de"); empty or missing lists are skipped.
	 *
	 * @throws IllegalArgumentException if the word has no language at all
	 */
	public static VocabEntry fromFields(String id, String kanji, String kana, List<String> romaji, List<String> alt,
										Map<String, List<String>> latinForms) {
		Map<String, Term> terms = new LinkedHashMap<>();
		if (kana != null) {
			terms.put(Languages.JAPANESE_CODE, japanese(kanji, kana, romaji, alt));
		}
		latinForms.forEach((language, forms) -> {
			if (forms != null && !forms.isEmpty()) {
				terms.put(language, Term.of(forms));
			}
		});
		return new VocabEntry(id, terms);
	}

	/** A Japanese term; romaji is generated from the kana when missing. */
	public static Term japanese(String kanji, String kana, List<String> romaji, List<String> alternatives) {
		Objects.requireNonNull(kana, "kana");
		List<String> romanization = romaji != null && !romaji.isEmpty() ? romaji : List.of(KanaConverter.toRomaji(kana));
		return new Term(kanji != null ? kanji : kana, kana, romanization, alternatives);
	}

	public Optional<Term> term(String language) {
		return Optional.ofNullable(terms.get(language));
	}

	/** True if the word exists in every given language. */
	public boolean has(String... languages) {
		for (String language : languages) {
			if (!terms.containsKey(language)) {
				return false;
			}
		}
		return true;
	}

	// Shortcuts for the Japanese and English terms (null / empty when the word has none)

	/** Main written form in kanji, or {@code null} for kana-only words (and words without Japanese). */
	public String kanji() {
		Term japanese = terms.get(Languages.JAPANESE_CODE);
		return japanese == null || japanese.written().equals(japanese.reading()) ? null : japanese.written();
	}

	public String kana() {
		Term japanese = terms.get(Languages.JAPANESE_CODE);
		return japanese == null ? null : japanese.reading();
	}

	public List<String> romaji() {
		Term japanese = terms.get(Languages.JAPANESE_CODE);
		return japanese == null ? List.of() : japanese.romanization();
	}

	/** Other Japanese spellings or readings, e.g. 脚 for 足, ゆく for 行く. */
	public List<String> alternatives() {
		Term japanese = terms.get(Languages.JAPANESE_CODE);
		return japanese == null ? List.of() : japanese.alternatives();
	}

	/** English meanings; the first one is the main one. */
	public List<String> en() {
		Term english = terms.get(Languages.ENGLISH_CODE);
		return english == null ? List.of() : english.forms();
	}

	/**
	 * How the word is written in Japanese.
	 *
	 * @param withKana add the kana reading after kanji, e.g. "食べる (たべる)"; ignored for kana-only words
	 */
	public String japaneseDisplay(boolean withKana) {
		String kanji = kanji();
		if (kanji == null) {
			return kana();
		}
		return withKana ? kanji + " (" + kana() + ")" : kanji;
	}
}
