package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.stats.PlayerStats;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HintTest {
	private static VocabEntry word(String kana, String romaji, String english) {
		return new VocabEntry(kana, null, kana, List.of(romaji), List.of(english));
	}

	private static String toJapanese(String romaji) {
		return Challenge.vocab(word("x", romaji, "x"), Direction.TO_TARGET, 0, false).hint();
	}

	private static String toEnglish(String english) {
		return Challenge.vocab(word("x", "x", english), Direction.FROM_TARGET, 0, false).hint();
	}

	@Test
	void japaneseHintShowsTheFirstSyllable() {
		assertEquals("ta____", toJapanese("taberu"));
		assertEquals("shi____", toJapanese("shinbun"));
		assertEquals("kyo_", toJapanese("kyou"));
		assertEquals("a___", toJapanese("asai"));
	}

	@Test
	void japaneseHintKeepsSpacesAndApostrophes() {
		assertEquals("ki_'__", toJapanese("kin'en"));
		assertEquals("ja__ _ _______", toJapanese("jack o lantern"));
	}

	@Test
	void englishHintShowsFirstLetters() {
		assertEquals("t_ e__", toEnglish("to eat"));
		assertEquals("I___ I____", toEnglish("Iron Ingot"));
		assertEquals("o____ s_____", toEnglish("(my) older sister (humble)"));
		assertEquals("w___-k____", toEnglish("well-known"));
	}

	@Test
	void hintNeverShowsTheWholeAnswer() {
		assertEquals("_", toJapanese("e"));
		assertEquals("i_", toJapanese("ie"));
		assertEquals("_", toEnglish("I"));
		assertEquals("_ _", toEnglish("a b"));
	}

	@Test
	void englishHintIsNotTheReading() {
		// 食べる → the hint is about the meaning, never "taberu", which would be an accepted answer
		VocabEntry taberu = new VocabEntry("食べる|たべる", "食べる", "たべる", List.of("taberu"), List.of("to eat"));
		assertEquals("t_ e__", Challenge.vocab(taberu, Direction.FROM_TARGET, 0, false).hint());
	}

	@Test
	void hintedAnswerKeepsTheStreakButNotTheBox() {
		PlayerStats stats = new PlayerStats();
		stats.recordCorrect("d/a", "a");
		assertEquals(2, stats.words.get("d/a").box);
		stats.recordCorrect("d/a", "a", true);
		assertEquals(2, stats.words.get("d/a").box, "hinted: box stays");
		assertEquals(2, stats.streak, "hinted: streak continues");
		stats.recordCorrect("d/new", "new", true);
		assertEquals(1, stats.words.get("d/new").box, "new word answered with a hint goes to box 1");
	}
}
