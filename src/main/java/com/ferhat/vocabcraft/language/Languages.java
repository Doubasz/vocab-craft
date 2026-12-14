package com.ferhat.vocabcraft.language;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The supported languages, by code. */
public final class Languages {
	public static final String JAPANESE_CODE = "ja";
	public static final String ENGLISH_CODE = "en";
	public static final String FRENCH_CODE = "fr";
	public static final String SPANISH_CODE = "es";
	public static final String GERMAN_CODE = "de";

	public static final Language JAPANESE = new JapaneseLanguage();
	public static final Language ENGLISH = new LatinLanguage(ENGLISH_CODE, "English", "(?:to|a|an|the) ", false);
	public static final Language FRENCH = new LatinLanguage(FRENCH_CODE, "French",
			"(?:(?:le|la|les|un|une|des|du|de la|se) |l'|s'|de l')", false);
	public static final Language SPANISH = new LatinLanguage(SPANISH_CODE, "Spanish",
			"(?:el|la|los|las|un|una|unos|unas|lo) ", false);
	public static final Language GERMAN = new LatinLanguage(GERMAN_CODE, "German",
			"(?:der|die|das|den|dem|des|ein|eine|einen|zu|sich) ", true);

	private static final Map<String, Language> BY_CODE = new LinkedHashMap<>();

	static {
		for (Language language : new Language[] {JAPANESE, ENGLISH, FRENCH, SPANISH, GERMAN}) {
			BY_CODE.put(language.code(), language);
		}
	}

	private Languages() {
	}

	public static Optional<Language> get(String code) {
		return Optional.ofNullable(code == null ? null : BY_CODE.get(code));
	}

	/** Every supported language, Japanese first. */
	public static Iterable<Language> all() {
		return BY_CODE.values();
	}

	public static boolean isSupported(String code) {
		return BY_CODE.containsKey(code);
	}
}
