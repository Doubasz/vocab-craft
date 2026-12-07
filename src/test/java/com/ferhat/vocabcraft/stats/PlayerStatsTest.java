package com.ferhat.vocabcraft.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStatsTest {
	private static final String TABERU = "jlpt_n5/食べる|たべる";
	private static final String AU = "jlpt_n5/会う|あう";

	@TempDir
	Path dir;

	@Test
	void countsAndStreaks() {
		PlayerStats stats = new PlayerStats();
		stats.recordCorrect(TABERU, "食べる = taberu / to eat");
		stats.recordCorrect(AU, "会う = au / to meet");
		stats.recordCorrect(TABERU, "食べる = taberu / to eat");
		assertEquals(3, stats.streak);
		stats.recordFailure(AU, "会う = au / to meet", false, 1, 0);
		stats.recordFailure("items/minecraft:bread", "パン = pan / Bread", true, 0, 12);
		stats.recordSkip("d/skipped");

		assertEquals(3, stats.correct);
		assertEquals(1, stats.wrong);
		assertEquals(1, stats.timeouts);
		assertEquals(1, stats.skipped);
		assertEquals(5, stats.answered(), "skips don't count as answered");
		assertEquals(60, stats.accuracyPercent());
		assertEquals(0, stats.streak);
		assertEquals(3, stats.bestStreak);
		assertEquals(1, stats.heartsLost);
		assertEquals(12, stats.itemsLost);
		assertEquals(2, stats.words.get(TABERU).correct);
	}

	@Test
	void skipKeepsTheStreak() {
		PlayerStats stats = new PlayerStats();
		stats.recordCorrect(TABERU, "食べる");
		stats.recordSkip("d/skipped");
		stats.recordCorrect(AU, "会う");
		assertEquals(2, stats.streak);
	}

	@Test
	void accuracyIsZeroWithoutAnswers() {
		assertEquals(0, new PlayerStats().accuracyPercent());
	}

	@Test
	void mostMissedOrdersByMissesThenRate() {
		PlayerStats stats = new PlayerStats();
		stats.recordFailure("d/a", "a", false, 1, 0);
		stats.recordFailure("d/a", "a", false, 1, 0);
		stats.recordCorrect("d/b", "b");
		stats.recordFailure("d/b", "b", false, 1, 0);
		stats.recordFailure("d/c", "c", false, 1, 0);
		stats.recordCorrect("d/never-missed", "ok");

		List<PlayerStats.Missed> missed = stats.mostMissed(5);
		assertEquals(List.of("d/a", "d/c", "d/b"), missed.stream().map(PlayerStats.Missed::key).toList());
		assertEquals(2, stats.mostMissed(2).size());
	}

	@Test
	void storeSavesAndLoadsPerPlayer() {
		UUID player = UUID.randomUUID();
		PlayerStatsStore store = new PlayerStatsStore();
		store.open(dir);
		store.get(player).recordCorrect(TABERU, "食べる = taberu / to eat");
		store.save(player);
		assertTrue(Files.exists(dir.resolve(player + ".json")));

		PlayerStatsStore reopened = new PlayerStatsStore();
		reopened.open(dir);
		PlayerStats loaded = reopened.get(player);
		assertEquals(1, loaded.correct);
		assertEquals("食べる = taberu / to eat", loaded.words.get(TABERU).label);
		assertEquals(0, reopened.get(UUID.randomUUID()).answered(), "unknown player starts from zero");
	}

	@Test
	void closeSavesAndForgets() {
		UUID player = UUID.randomUUID();
		PlayerStatsStore store = new PlayerStatsStore();
		store.open(dir);
		PlayerStats before = store.get(player);
		before.recordSkip("d/skipped");
		store.close();
		assertTrue(Files.exists(dir.resolve(player + ".json")));

		store.open(dir);
		PlayerStats after = store.get(player);
		assertNotSame(before, after);
		assertEquals(1, after.skipped);
	}

	@Test
	void brokenFileIsKeptAsBackup() throws IOException {
		UUID player = UUID.randomUUID();
		Files.writeString(dir.resolve(player + ".json"), "{\"correct\": 3,", StandardCharsets.UTF_8);
		PlayerStatsStore store = new PlayerStatsStore();
		store.open(dir);
		assertEquals(0, store.get(player).correct);
		assertTrue(Files.exists(dir.resolve(player + ".json.broken")));
	}
}
