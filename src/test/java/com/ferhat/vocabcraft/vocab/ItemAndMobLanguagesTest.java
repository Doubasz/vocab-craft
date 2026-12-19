package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.challenge.Direction;
import com.ferhat.vocabcraft.language.LanguagePair;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemAndMobLanguagesTest {
	/** Names are written without articles: "chat", not "le chat". */
	private static final Map<String, Pattern> ARTICLES = Map.of(
			"fr", Pattern.compile("^(le|la|les|un|une|des) |^l'"),
			"es", Pattern.compile("^(el|la|los|las|un|una) "),
			"de", Pattern.compile("^(der|die|das|ein|eine) "));

	@Test
	void everyItemAndMobHasAllFiveLanguages() {
		for (ItemDictionary dictionary : new ItemDictionary[] {ItemDictionary.loadCurated(), ItemDictionary.loadMobs()}) {
			dictionary.entries().forEach((id, entry) -> {
				assertTrue(entry.has("ja", "en", "fr", "es", "de"), id + " " + entry.terms().keySet());
				ARTICLES.forEach((language, article) -> entry.term(language).orElseThrow().forms().forEach(form ->
						assertFalse(article.matcher(form).find(), id + " " + language + ": " + form)));
			});
		}
	}

	@Test
	void itemAndMobChallengesWorkInOtherLanguages() {
		VocabEntry pickaxe = ItemDictionary.loadCurated().get("minecraft:diamond_pickaxe").orElseThrow();
		Challenge toFrench = Challenge.item(LanguagePair.of("en", "fr"), pickaxe, Direction.TO_TARGET, 0, false, null);
		assertEquals("diamond pickaxe", toFrench.prompt());
		assertTrue(toFrench.isCorrect("pioche en diamant"));
		assertEquals("items/diamond_pickaxe@fr", toFrench.wordKey());

		VocabEntry pig = ItemDictionary.loadMobs().get("minecraft:pig").orElseThrow();
		Challenge toGerman = Challenge.mob(LanguagePair.of("es", "de"), pig, Direction.TO_TARGET, 0, false);
		assertEquals("cerdo", toGerman.prompt());
		assertTrue(toGerman.isCorrect("Schwein"));
		assertTrue(toGerman.isCorrect("das Schwein"));
		Challenge fromJapanese = Challenge.mob(LanguagePair.of("fr", "ja"), pig, Direction.FROM_TARGET, 0, false);
		assertTrue(fromJapanese.isCorrect("cochon"));
	}
}
