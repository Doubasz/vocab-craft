package com.ferhat.vocabcraft.text;

import com.ferhat.vocabcraft.VocabCraftMod;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The mod's texts in the language a player speaks (en, fr, es, de, ja), read from the mod's own lang files
 * (assets/vocabcraft/lang/*.json). Translated on the server, so players without the mod get their language in
 * chat too, and the quiz panel uses the same files. Missing keys fall back to English, then to the key itself.
 */
public final class Messages {
	private static final Map<String, String> LOCALES = Map.of(
			"en", "en_us", "fr", "fr_fr", "es", "es_es", "de", "de_de", "ja", "ja_jp");
	private static final String FALLBACK = "en";
	private static final Map<String, Map<String, String>> TABLES = new ConcurrentHashMap<>();

	private Messages() {
	}

	/** The text for {@code key} in the language, with {@code %s} filled in from {@code args}. */
	public static String get(String language, String key, Object... args) {
		String pattern = table(language).get(key);
		if (pattern == null) {
			pattern = table(FALLBACK).getOrDefault(key, key);
		}
		try {
			return String.format(Locale.ROOT, pattern, args);
		} catch (IllegalFormatException e) {
			return pattern;
		}
	}

	/** "Japanese", "japonais", "日本語"…: the name of {@code code} in {@code language}. */
	public static String languageName(String language, String code) {
		return get(language, "vocabcraft.language." + code);
	}

	/** "Say it in Spanish", "Dis-le en espagnol"…: the quiz instruction for answering in {@code answerLanguage}. */
	public static String sayIt(String language, String answerLanguage) {
		return get(language, "vocabcraft.say_it." + answerLanguage);
	}

	/** Upper case with the language's rules (the panel header). */
	public static String upper(String language, String text) {
		return text.toUpperCase(Locale.forLanguageTag(language));
	}

	private static Map<String, String> table(String language) {
		String locale = LOCALES.getOrDefault(language, LOCALES.get(FALLBACK));
		return TABLES.computeIfAbsent(locale, Messages::load);
	}

	private static Map<String, String> load(String locale) {
		String path = "/assets/" + VocabCraftMod.MOD_ID + "/lang/" + locale + ".json";
		try (InputStream in = Messages.class.getResourceAsStream(path)) {
			if (in == null) {
				return Map.of();
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				Map<String, String> table = new Gson().fromJson(reader, new TypeToken<Map<String, String>>() { }.getType());
				return table == null ? Map.of() : Map.copyOf(table);
			}
		} catch (Exception e) {
			VocabCraftMod.LOGGER.error("Could not read {}", path, e);
			return Map.of();
		}
	}
}
