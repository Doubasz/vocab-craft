package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.challenge.Direction;
import com.ferhat.vocabcraft.language.LanguagePair;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultilingualDecksTest {
	private static final VocabRepository REPOSITORY = VocabRepository.load(null);

	@Test
	void bundledDecksLoadWithEveryLanguage() {
		assertTrue(REPOSITORY.errors().isEmpty(), REPOSITORY.errors().toString());
		int total = 0;
		for (int level = 1; level <= 5; level++) {
			Deck deck = REPOSITORY.deck("words_" + level).orElseThrow();
			assertTrue(deck.words().size() > 200, deck.id() + " has " + deck.words().size() + " words");
			assertEquals(Set.of("ja", "en", "fr", "es", "de"), VocabRepository.languages(deck));
			assertTrue(deck.ordered(), deck.id() + " lists its words easiest first");
			for (VocabEntry word : deck.words()) {
				assertTrue(word.has("ja", "en", "fr", "es", "de"), word.id());
			}
			total += deck.words().size();
		}
		assertTrue(total > 2500, total + " words");
	}

	@Test
	void easiestWordsComeFirst() {
		List<String> first = REPOSITORY.deck("words_1").orElseThrow().words().subList(0, 100).stream()
				.map(word -> word.term("fr").orElseThrow().forms().getFirst()).toList();
		assertTrue(first.containsAll(List.of("et", "mais", "très")), first.toString());
		List<String> french = multilingualFrench();
		assertTrue(!french.contains("blanchisserie"), "rare forms are not shown");
		assertTrue(french.contains("lessive"), "word_fixes.json: laundry → lessive");
	}

	/** Main French form of every multilingual word. */
	private static List<String> multilingualFrench() {
		return VocabRepository.MULTILINGUAL_DECKS.stream()
				.flatMap(id -> REPOSITORY.deck(id).orElseThrow().words().stream())
				.map(word -> word.term("fr").orElseThrow().forms().getFirst()).toList();
	}

	@Test
	void anyPairWorks() {
		VocabEntry cat = VocabRepository.MULTILINGUAL_DECKS.stream()
				.flatMap(id -> REPOSITORY.deck(id).orElseThrow().words().stream())
				.filter(word -> word.id().equals("cat|noun")).findFirst().orElseThrow();
		for (String[] pair : List.of(new String[] {"en", "fr"}, new String[] {"fr", "es"}, new String[] {"de", "ja"},
				new String[] {"ja", "en"}, new String[] {"es", "de"})) {
			Challenge challenge = Challenge.vocab(LanguagePair.of(pair[0], pair[1]), "words_1", cat, Direction.TO_TARGET,
					0, false, List.of());
			String answer = switch (pair[1]) {
				case "en" -> "cat";
				case "fr" -> "chat";
				case "es" -> "gato";
				case "de" -> "Katze";
				default -> "neko";
			};
			assertTrue(challenge.isCorrect(answer), String.join(">", pair));
		}
	}
}
