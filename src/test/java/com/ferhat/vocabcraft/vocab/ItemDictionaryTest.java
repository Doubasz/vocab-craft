package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.challenge.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDictionaryTest {
	/** A tiny stand-in for the locally generated game names file. */
	private static final String GAME_NAMES = """
			[
			  {"item": "minecraft:iron_ingot", "kanji": "鉄インゴット", "kana": "てついんごっと", "en": ["Iron Ingot"]},
			  {"item": "minecraft:basalt", "kanji": "玄武岩", "kana": "げんぶがん", "en": ["Basalt"]}
			]
			""";

	@Test
	void curatedDictionaryLoads() {
		ItemDictionary dictionary = ItemDictionary.loadCurated();
		assertTrue(dictionary.entries().size() >= 150, "expected at least 150 curated items");
		dictionary.entries().keySet().forEach(id -> assertTrue(id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), id));
	}

	@Test
	void curatedEntriesAcceptTheirOwnForms() {
		ItemDictionary.loadCurated().entries().forEach((itemId, word) -> {
			assertTrue(word.romaji().getFirst().matches("[a-z' ]+"), itemId + " → " + word.romaji().getFirst());
			Challenge toJp = Challenge.item(word, Direction.TO_TARGET, 0, false, null);
			word.romaji().forEach(romaji -> assertTrue(toJp.isCorrect(romaji), itemId + " / " + romaji));
			assertTrue(toJp.isCorrect(word.kana()), itemId + " kana");
			if (word.kanji() != null) {
				assertTrue(toJp.isCorrect(word.kanji()), itemId + " kanji");
			}
			Challenge toEn = Challenge.item(word, Direction.FROM_TARGET, 0, false, null);
			word.en().forEach(en -> assertTrue(toEn.isCorrect(en), itemId + " / " + en));
		});
	}

	@Test
	void curatedLookups() {
		VocabEntry diamond = ItemDictionary.loadCurated().get("minecraft:diamond").orElseThrow();
		assertEquals("ダイヤモンド", diamond.kana());
		assertEquals("diamond", diamond.id());
		assertAccepts(ItemDictionary.loadCurated(), "minecraft:diamond_sword", "daiyamondonoken", "ダイヤモンドの剣");
		assertAccepts(ItemDictionary.loadCurated(), "minecraft:tnt", "TNT", "tiienutii");
	}

	@Test
	void withoutGameNamesFileOnlyCuratedItems(@TempDir Path dir) throws IOException {
		ItemDictionary all = ItemDictionary.loadAll(dir.resolve("items_vanilla.json"));
		assertEquals(ItemDictionary.loadCurated().entries().keySet(), all.entries().keySet());
	}

	@Test
	void gameNamesFileAddsItemsAndAlternatives(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("items_vanilla.json");
		Files.writeString(file, GAME_NAMES, StandardCharsets.UTF_8);
		ItemDictionary all = ItemDictionary.loadAll(file);

		assertEquals(ItemDictionary.loadCurated().entries().size() + 1, all.entries().size(), "basalt is new");
		assertAccepts(all, "minecraft:basalt", "genbugan", "玄武岩");

		VocabEntry iron = all.get("minecraft:iron_ingot").orElseThrow();
		assertEquals("鉄", iron.kanji(), "the curated name stays the main answer");
		assertAccepts(all, "minecraft:iron_ingot", "tetsu", "鉄インゴット", "tetsuingotto");
	}

	@Test
	void curatedAlternativesAreParsed() {
		String json = "[{\"item\": \"minecraft:iron_chestplate\", \"kanji\": \"鉄の胸当て\", \"kana\": \"てつのむねあて\","
				+ " \"alt\": [\"鉄のチェストプレート\"], \"en\": [\"iron chestplate\"]}]";
		ItemDictionary dictionary = ItemDictionary.parse(new StringReader(json));
		assertEquals("tetsunomuneate", dictionary.get("minecraft:iron_chestplate").orElseThrow().romaji().getFirst());
		assertAccepts(dictionary, "minecraft:iron_chestplate", "tetsu no muneate", "鉄のチェストプレート");
	}

	@Test
	void rejectsMissingFields() {
		String json = "[{\"item\": \"minecraft:stick\", \"kana\": \"ぼう\"}]";
		assertThrows(IllegalArgumentException.class, () -> ItemDictionary.parse(new StringReader(json)));
	}

	@Test
	void rejectsDuplicates() {
		String entry = "{\"item\": \"minecraft:stick\", \"kana\": \"ぼう\", \"en\": [\"stick\"]}";
		assertThrows(IllegalArgumentException.class,
				() -> ItemDictionary.parse(new StringReader("[" + entry + "," + entry + "]")));
	}

	private static void assertAccepts(ItemDictionary dictionary, String itemId, String... answers) {
		VocabEntry word = dictionary.get(itemId).orElseThrow(() -> new AssertionError(itemId + " missing"));
		Challenge challenge = Challenge.item(word, Direction.TO_TARGET, 0, false, null);
		for (String answer : answers) {
			assertTrue(challenge.isCorrect(answer), itemId + " should accept " + answer);
		}
	}
}
