package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.vocab.Deck;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import com.ferhat.vocabcraft.vocab.VocabRepository;
import org.junit.jupiter.api.Test;
import com.ferhat.vocabcraft.language.Languages;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LanguagePairChallengeTest {
	private static final Deck DECK = VocabRepository.parse(new StringReader("""
			{"id": "basic", "words": [
			  {"id": "cat", "kanji": "猫", "kana": "ねこ", "en": ["cat"], "fr": ["chat"], "es": ["gato"],
			   "de": ["Katze"]},
			  {"id": "water", "en": ["water"], "fr": ["eau"], "de": ["Wasser"]}
			]}"""), "basic");
	private static final VocabEntry CAT = DECK.words().get(0);
	private static final VocabEntry WATER = DECK.words().get(1);

	private static Challenge challenge(String known, String target, VocabEntry word, Direction direction) {
		return Challenge.vocab(LanguagePair.of(known, target), "basic", word, direction, 0, false, List.of());
	}

	@Test
	void englishSpeakerLearningFrench() {
		Challenge toFrench = challenge("en", "fr", CAT, Direction.TO_TARGET);
		assertEquals("cat", toFrench.prompt());
		assertEquals("French", toFrench.answerLanguage().name());
		assertTrue(toFrench.isCorrect("chat"));
		assertTrue(toFrench.isCorrect("le chat"), "a typed article is still accepted");
		assertFalse(toFrench.isCorrect("cat"));
		assertEquals("c___", toFrench.hint());
		assertEquals("chat = cat", toFrench.solution());
		assertEquals("basic/cat@fr", toFrench.wordKey());

		Challenge fromFrench = challenge("en", "fr", CAT, Direction.FROM_TARGET);
		assertEquals("chat", fromFrench.prompt());
		assertTrue(fromFrench.isCorrect("cat"));
		assertFalse(fromFrench.isCorrect("chat"));
	}

	@Test
	void frenchSpeakerLearningJapanese() {
		Challenge toJapanese = challenge("fr", "ja", CAT, Direction.TO_TARGET);
		assertEquals("chat", toJapanese.prompt());
		assertTrue(toJapanese.isCorrect("neko"));
		assertTrue(toJapanese.isCorrect("猫"));
		assertEquals("ne__", toJapanese.hint());
		assertEquals("猫 = neko / chat", toJapanese.solution());
		assertEquals("basic/cat", toJapanese.wordKey());

		Challenge fromJapanese = challenge("fr", "ja", CAT, Direction.FROM_TARGET);
		assertEquals("猫", fromJapanese.prompt());
		assertTrue(fromJapanese.isCorrect("chat"));
		assertTrue(fromJapanese.isCorrect("neko"), "the reading is accepted, as for English speakers");
		assertFalse(fromJapanese.isCorrect("cat"));
	}

	@Test
	void japaneseSpeakerLearningGerman() {
		Challenge toGerman = challenge("ja", "de", CAT, Direction.TO_TARGET);
		assertEquals("猫", toGerman.prompt());
		assertTrue(toGerman.isCorrect("Katze"));
		Challenge fromGerman = challenge("ja", "de", CAT, Direction.FROM_TARGET);
		assertTrue(fromGerman.isCorrect("ねこ"));
		assertTrue(fromGerman.isCorrect("neko"));
		assertEquals("Katze = 猫", fromGerman.solution());
	}

	@Test
	void wordsMissingALanguageAreSkipped() {
		VocabRepository repository = VocabRepository.load(null);
		assertEquals(1, repository.forPair(DECK, LanguagePair.of("en", "es")).words().size());
		assertEquals(2, repository.forPair(DECK, LanguagePair.of("en", "fr")).words().size());
		assertEquals(1, repository.forPair(DECK, LanguagePair.of("en", "ja")).words().size());
		assertThrows(IllegalArgumentException.class, () -> challenge("en", "ja", WATER, Direction.TO_TARGET));
		assertEquals(List.of("ja", "de", "en", "es", "fr"), List.copyOf(VocabRepository.languages(DECK)));
	}

	@Test
	void synonymsWorkInBothDirections(@TempDir Path dir) throws IOException {
		Files.writeString(dir.resolve("size.json"), """
				{"words": [
				  {"id": "big", "kanji": "大きい", "kana": "おおきい", "en": ["big"], "fr": ["grand"]},
				  {"id": "large", "kanji": "大きい", "kana": "おおきい", "en": ["large"], "fr": ["gros"]}
				]}""", StandardCharsets.UTF_8);
		VocabRepository repository = VocabRepository.load(dir);
		VocabEntry big = repository.deck("size").orElseThrow().words().get(0);

		List<VocabEntry> sameJapanese = repository.synonyms(big, List.of("size"), Languages.JAPANESE, Languages.ENGLISH);
		assertEquals(List.of("large"), sameJapanese.stream().map(VocabEntry::id).toList());
		Challenge fromJapanese = Challenge.vocab(LanguagePair.DEFAULT, "size", big, Direction.FROM_TARGET, 0, false,
				sameJapanese);
		assertEquals("大きい", fromJapanese.prompt());
		assertTrue(fromJapanese.isCorrect("big"));
		assertTrue(fromJapanese.isCorrect("large"), "the other word shown as 大きい is accepted too");

		assertTrue(repository.synonyms(big, List.of("size"), Languages.ENGLISH, Languages.JAPANESE).isEmpty(),
				"no other word is shown as \"big\"");
	}

	@Test
	void itemNamesInOtherLanguagesAreMerged() {
		var curated = com.ferhat.vocabcraft.vocab.ItemDictionary.parse(new StringReader("""
				[{"item": "minecraft:bread", "kana": "パン", "en": ["Bread"], "fr": ["pain"]}]"""));
		var game = com.ferhat.vocabcraft.vocab.ItemDictionary.parse(new StringReader("""
				[{"item": "minecraft:bread", "kana": "パン", "en": ["Bread loaf"], "de": ["Brot"]}]"""));
		VocabEntry bread = com.ferhat.vocabcraft.vocab.ItemDictionary.merge(game, curated).get("minecraft:bread")
				.orElseThrow();
		assertEquals(Map.of("ja", "パン", "en", "Bread", "fr", "pain", "de", "Brot"),
				Map.of("ja", bread.terms().get("ja").written(), "en", bread.terms().get("en").written(),
						"fr", bread.terms().get("fr").written(), "de", bread.terms().get("de").written()));
		assertEquals(List.of("Bread", "Bread loaf"), bread.en());
	}
}
