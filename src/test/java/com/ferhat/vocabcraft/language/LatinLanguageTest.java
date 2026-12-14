package com.ferhat.vocabcraft.language;

import com.ferhat.vocabcraft.vocab.Term;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LatinLanguageTest {
	private static boolean matches(Language language, String input, String... forms) {
		return language.matches(input, List.of(forms));
	}

	@Test
	void englishKeepsTheOldRules() {
		assertTrue(matches(Languages.ENGLISH, "eat", "to eat"));
		assertTrue(matches(Languages.ENGLISH, "The Cat!", "cat"));
		assertTrue(matches(Languages.ENGLISH, "older sister", "(my) older sister (humble)"));
		assertFalse(matches(Languages.ENGLISH, "dog", "cat"));
		assertFalse(matches(Languages.ENGLISH, "  ", "cat"));
	}

	@Test
	void frenchIgnoresArticlesAndAccents() {
		assertTrue(matches(Languages.FRENCH, "chat", "le chat"));
		assertTrue(matches(Languages.FRENCH, "un chat", "le chat"));
		assertTrue(matches(Languages.FRENCH, "eau", "l'eau"));
		assertTrue(matches(Languages.FRENCH, "l’eau", "l'eau"));
		assertTrue(matches(Languages.FRENCH, "cafe", "le café"));
		assertTrue(matches(Languages.FRENCH, "pomme de terre", "la pomme de terre"));
		assertTrue(matches(Languages.FRENCH, "laver", "se laver"));
		assertTrue(matches(Languages.FRENCH, "oeuf", "l'œuf"));
		assertFalse(matches(Languages.FRENCH, "chien", "le chat"));
	}

	@Test
	void spanishIgnoresArticlesAndAccents() {
		assertTrue(matches(Languages.SPANISH, "gato", "el gato"));
		assertTrue(matches(Languages.SPANISH, "las manzanas", "manzanas"));
		assertTrue(matches(Languages.SPANISH, "arbol", "el árbol"));
		assertTrue(matches(Languages.SPANISH, "nino", "el niño"));
		assertTrue(matches(Languages.SPANISH, "¡hola!", "hola"));
	}

	@Test
	void germanAcceptsUmlautSpellingsAndSharpS() {
		assertTrue(matches(Languages.GERMAN, "Katze", "die Katze"));
		assertTrue(matches(Languages.GERMAN, "katze", "die Katze"));
		assertTrue(matches(Languages.GERMAN, "Mädchen", "das Mädchen"));
		assertTrue(matches(Languages.GERMAN, "madchen", "das Mädchen"));
		assertTrue(matches(Languages.GERMAN, "maedchen", "das Mädchen"));
		assertTrue(matches(Languages.GERMAN, "strasse", "die Straße"));
		assertTrue(matches(Languages.GERMAN, "essen", "zu essen"));
		assertFalse(matches(Languages.GERMAN, "Hund", "die Katze"));
	}

	@Test
	void hintShowsTheFirstLetterOfEachWord() {
		assertEquals("c___", Languages.FRENCH.hint(Term.of(List.of("chat"))));
		assertEquals("p____ d_ t____", Languages.FRENCH.hint(Term.of(List.of("pomme de terre"))));
		assertEquals("_", Languages.ENGLISH.hint(Term.of(List.of("I"))));
	}

	@Test
	void keyGroupsFormsWithTheSameMeaning() {
		assertEquals(Languages.FRENCH.key("le chat"), Languages.FRENCH.key("chat"));
		assertEquals(Languages.ENGLISH.key("to eat"), Languages.ENGLISH.key("eat (food)"));
	}

	@Test
	void languagePairFallsBackToDefault() {
		assertEquals(LanguagePair.DEFAULT, LanguagePair.of("xx", "ja"));
		assertEquals(LanguagePair.DEFAULT, LanguagePair.of("fr", "fr"));
		assertEquals("fr>es", LanguagePair.of("fr", "es").toString());
	}
}
