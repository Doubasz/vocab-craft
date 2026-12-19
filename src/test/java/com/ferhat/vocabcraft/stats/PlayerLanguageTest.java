package com.ferhat.vocabcraft.stats;

import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.vocab.VocabRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerLanguageTest {
	private static final LanguagePair SERVER = LanguagePair.of("en", "ja");

	@Test
	void playerWithoutChoiceUsesServerDefault() {
		assertSame(SERVER, new PlayerStats().languagePair(SERVER));
	}

	@Test
	void playerChoiceWinsAndResetGoesBack() {
		PlayerStats stats = new PlayerStats();
		stats.setLanguagePair(LanguagePair.of("fr", "es"));
		assertEquals("fr>es", stats.languagePair(SERVER).toString());
		stats.setLanguagePair(null);
		assertSame(SERVER, stats.languagePair(SERVER));
		assertNull(stats.knownLanguage);
	}

	@Test
	void unsupportedChoiceInFileFallsBackToServer() {
		PlayerStats stats = new PlayerStats();
		stats.knownLanguage = "fr";
		stats.targetLanguage = "it";
		assertSame(SERVER, stats.languagePair(SERVER));
	}

	@Test
	void choiceIsSavedWithStats(@TempDir Path directory) {
		UUID player = UUID.randomUUID();
		PlayerStatsStore store = new PlayerStatsStore();
		store.open(directory);
		store.get(player).setLanguagePair(LanguagePair.of("de", "fr"));
		store.close();

		PlayerStatsStore reopened = new PlayerStatsStore();
		reopened.open(directory);
		assertEquals("de>fr", reopened.get(player).languagePair(SERVER).toString());
		reopened.close();
	}

	@Test
	void playerLearningAnotherLanguageGetsStarterDeck() {
		VocabRepository vocab = VocabRepository.load(null);
		List<String> jlptOnly = List.of("jlpt_n5");
		assertEquals(jlptOnly, vocab.decksFor(jlptOnly, SERVER));
		LanguagePair french = LanguagePair.of("en", "fr");
		assertEquals(0, vocab.wordCount(jlptOnly, french));
		assertEquals(List.of(VocabRepository.MULTILINGUAL_STARTER_DECK), vocab.decksFor(jlptOnly, french));
		assertTrue(vocab.wordCount(vocab.decksFor(jlptOnly, french), french) > 400);
	}
}
