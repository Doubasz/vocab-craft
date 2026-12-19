package com.ferhat.vocabcraft.text;

import com.ferhat.vocabcraft.reward.StreakReward;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagesTest {
	private static final Path LANG = Path.of("src/main/resources/assets/vocabcraft/lang");
	private static final List<String> LANGUAGES = List.of("en", "fr", "es", "de", "ja");
	private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d\\$)?s");

	private static Map<String, String> file(String locale) throws IOException {
		try (Reader reader = Files.newBufferedReader(LANG.resolve(locale + ".json"), StandardCharsets.UTF_8)) {
			return new Gson().fromJson(reader, new TypeToken<Map<String, String>>() { }.getType());
		}
	}

	private static long placeholders(String text) {
		return PLACEHOLDER.matcher(text).results().count();
	}

	@Test
	void everyLanguageHasEveryKeyWithTheSamePlaceholders() throws IOException {
		Map<String, String> english = file("en_us");
		for (String locale : List.of("fr_fr", "es_es", "de_de", "ja_jp")) {
			Map<String, String> other = file(locale);
			assertEquals(english.keySet(), other.keySet(), locale);
			english.forEach((key, text) -> assertEquals(placeholders(text), placeholders(other.get(key)), locale + " " + key));
		}
	}

	@Test
	void everyKeyUsedInTheCodeExists() throws IOException {
		Map<String, String> english = file("en_us");
		List<String> missing = new ArrayList<>();
		Pattern used = Pattern.compile("\"(vocabcraft\\.(?:chat|hud|lang_cmd|stats)\\.[a-z_]+)\"");
		try (Stream<Path> files = Stream.concat(Files.walk(Path.of("src/main/java")), Files.walk(Path.of("src/client/java")))) {
			for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				Matcher matcher = used.matcher(Files.readString(file));
				while (matcher.find()) {
					if (!english.containsKey(matcher.group(1))) {
						missing.add(file.getFileName() + ": " + matcher.group(1));
					}
				}
			}
		}
		// Keys built from a name: stats lines, reasons, rewards, language names and instructions
		for (String name : List.of("answered", "wrong", "streak", "lost", "words")) {
			for (String key : List.of("vocabcraft.stats." + name, "vocabcraft.stats." + name + "_value")) {
				if (!english.containsKey(key)) missing.add(key);
			}
		}
		for (String reason : List.of("paused", "skipped")) {
			if (!english.containsKey("vocabcraft.reason." + reason)) missing.add(reason);
		}
		for (StreakReward.Tier tier : StreakReward.Tier.values()) {
			if (!english.containsKey(tier.messageKey())) missing.add(tier.messageKey());
		}
		for (String code : LANGUAGES) {
			for (String key : List.of("vocabcraft.language." + code, "vocabcraft.say_it." + code)) {
				if (!english.containsKey(key)) missing.add(key);
			}
		}
		assertTrue(missing.isEmpty(), missing.toString());
	}

	@Test
	void translatesAndFillsIn() {
		assertEquals("Say it in Spanish", Messages.sayIt("en", "es"));
		assertEquals("Dis-le en espagnol", Messages.sayIt("fr", "es"));
		assertEquals("Sag es auf Spanisch", Messages.sayIt("de", "es"));
		assertEquals("スペイン語で言って", Messages.sayIt("ja", "es"));
		assertEquals("DILO EN ESPAÑOL", Messages.upper("es", Messages.sayIt("es", "es")));
		assertEquals("(3 d'affilée)", Messages.get("fr", "vocabcraft.chat.in_a_row", 3));
		assertEquals("12  (10 correct, 83%)", Messages.get("en", "vocabcraft.stats.answered_value", 12, 10, 83));
		assertEquals("words_1の454語", Messages.get("ja", "vocabcraft.lang_cmd.words_from", 454, "words_1"));
	}

	@Test
	void unknownLanguageOrKeyFallsBack() {
		assertEquals("Hints are turned off.", Messages.get("it", "vocabcraft.chat.hints_off"));
		assertEquals("vocabcraft.nothing", Messages.get("fr", "vocabcraft.nothing"));
	}
}
