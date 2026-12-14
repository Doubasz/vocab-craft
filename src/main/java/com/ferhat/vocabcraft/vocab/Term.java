package com.ferhat.vocabcraft.vocab;

import java.util.List;
import java.util.Objects;

/**
 * A word in one language.
 *
 * @param written       main written form, shown in prompts and solutions ("猫", "chat", "to eat")
 * @param reading       how it is read, for languages with a separate reading (Japanese kana), else {@code null}
 * @param romanization  accepted Latin-alphabet spellings of the reading (Japanese romaji); empty if none
 * @param alternatives  other accepted forms: more meanings ("to see"), spellings (脚) or readings (ゆく)
 */
public record Term(String written, String reading, List<String> romanization, List<String> alternatives) {
	public Term {
		Objects.requireNonNull(written, "written");
		romanization = romanization == null ? List.of() : List.copyOf(romanization);
		alternatives = alternatives == null ? List.of() : List.copyOf(alternatives);
	}

	/** A term with no separate reading: the first form is the main one, the others are also accepted. */
	public static Term of(List<String> forms) {
		if (forms == null || forms.isEmpty()) {
			throw new IllegalArgumentException("a term needs at least one form");
		}
		return new Term(forms.getFirst(), null, List.of(), forms.subList(1, forms.size()));
	}

	/** The main form followed by the alternatives. */
	public List<String> forms() {
		return java.util.stream.Stream.concat(java.util.stream.Stream.of(written), alternatives.stream()).toList();
	}
}
