package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.challenge.ChallengeType;
import com.ferhat.vocabcraft.challenge.Direction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobNamesTest {
	@Test
	void mobListLoads() {
		Map<String, VocabEntry> mobs = ItemDictionary.loadMobs().entries();
		assertTrue(mobs.size() >= 80, "expected at least 80 mobs, got " + mobs.size());
		mobs.forEach((id, entry) -> {
			assertTrue(id.startsWith("minecraft:"), id);
			assertTrue(entry.romaji().getFirst().matches("[a-z' ]+"), id + " romaji: " + entry.romaji());
		});
	}

	@Test
	void katakanaRomajiAndKanjiAreAccepted() {
		Map<String, VocabEntry> mobs = ItemDictionary.loadMobs().entries();
		VocabEntry zombie = mobs.get("minecraft:zombie");
		Challenge toJapanese = Challenge.mob(zombie, Direction.TO_TARGET, 0, false);
		assertEquals(ChallengeType.MOB, toJapanese.type());
		assertEquals("mobs/zombie", toJapanese.wordKey());
		assertEquals("Zombie", toJapanese.prompt());
		assertTrue(toJapanese.isCorrect("zonbi"));
		assertTrue(toJapanese.isCorrect("ゾンビ"));
		assertTrue(toJapanese.isCorrect("ぞんび"));

		VocabEntry cow = mobs.get("minecraft:cow");
		assertTrue(Challenge.mob(cow, Direction.TO_TARGET, 0, false).isCorrect("ウシ"));
		assertTrue(Challenge.mob(cow, Direction.TO_TARGET, 0, false).isCorrect("牛"));
		Challenge toEnglish = Challenge.mob(cow, Direction.FROM_TARGET, 0, false);
		assertEquals("牛", toEnglish.prompt());
		assertTrue(toEnglish.isCorrect("cow"));
		assertTrue(Challenge.mob(mobs.get("minecraft:polar_bear"), Direction.TO_TARGET, 0, false).isCorrect("shirokuma"));
	}
}
