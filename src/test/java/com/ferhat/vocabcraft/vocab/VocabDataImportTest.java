package com.ferhat.vocabcraft.vocab;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VocabDataImportTest {
	@TempDir
	Path configDir;

	@Test
	void importWritesADeckAndReloads() throws IOException {
		VocabData data = VocabData.load(configDir);
		assertTrue(Files.isDirectory(data.importDir()), "import folder is created at startup");
		Files.writeString(data.importDir().resolve("My Food (Anki).txt"),
				"#separator:tab\n寿司\tすし\tsushi\nラーメン\tラーメン\tramen\n", StandardCharsets.UTF_8);
		assertEquals(List.of("My Food (Anki).txt"), data.importableFiles());

		VocabData.ImportReport report = data.importAnki("My Food (Anki).txt", Optional.empty());

		assertEquals("my_food_anki", report.deckId());
		assertEquals(2, report.words());
		assertFalse(report.replaced());
		assertTrue(Files.exists(configDir.resolve("decks/my_food_anki.json")));
		Deck deck = data.vocab().deck("my_food_anki").orElseThrow();
		assertEquals("My Food (Anki)", deck.title());
		assertEquals("sushi", deck.words().getFirst().romaji().getFirst());

		assertTrue(data.importAnki("My Food (Anki).txt", Optional.empty()).replaced(), "a second import replaces");
	}

	@Test
	void onlyFilesInsideTheImportFolder() {
		VocabData data = VocabData.load(configDir);
		assertThrows(IllegalArgumentException.class, () -> data.importAnki("../config.json", Optional.empty()));
		assertThrows(IllegalArgumentException.class, () -> data.importAnki("..", Optional.empty()));
		assertThrows(IllegalArgumentException.class, () -> data.importAnki("missing.txt", Optional.empty()));
	}

	@Test
	void fileWithNoWordsIsRefused() throws IOException {
		VocabData data = VocabData.load(configDir);
		Files.writeString(data.importDir().resolve("empty.csv"), "a,b,c\n", StandardCharsets.UTF_8);
		assertThrows(IllegalArgumentException.class, () -> data.importAnki("empty.csv", Optional.empty()));
		assertFalse(Files.exists(configDir.resolve("decks/empty.json")));
	}

	@Test
	void deckIdsAreSafeAndNeverReplaceBundledDecks() {
		assertEquals("core_2k_anki", VocabData.deckId("Core 2k (Anki)"));
		assertEquals("my_jlpt_n5", VocabData.deckId("JLPT N5"));
		assertEquals("anki", VocabData.deckId("日本語"));
	}
}
