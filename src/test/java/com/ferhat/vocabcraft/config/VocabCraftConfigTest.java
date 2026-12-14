package com.ferhat.vocabcraft.config;

import com.ferhat.vocabcraft.penalty.ItemPenaltyMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VocabCraftConfigTest {
	@TempDir
	Path dir;

	@Test
	void loadWritesDefaults() {
		Path file = dir.resolve("config.json");
		VocabCraftConfig config = VocabCraftConfig.load(file);
		assertTrue(Files.exists(file));
		assertEquals(180, config.minIntervalSeconds);
		assertEquals(List.of("jlpt_n5"), config.enabledDecks);
	}

	@Test
	void pausedIsKeptAcrossRestarts() {
		Path file = dir.resolve("config.json");
		VocabCraftConfig config = VocabCraftConfig.load(file);
		assertFalse(config.paused);
		config.paused = true;
		config.save();
		assertTrue(VocabCraftConfig.load(file).paused);
	}

	@Test
	void reloadUpdatesTheSameObject() throws IOException {
		Path file = dir.resolve("config.json");
		VocabCraftConfig config = VocabCraftConfig.load(file);
		VocabCraftConfig sameReference = config;

		Files.writeString(file, """
				{"timeLimitSeconds": 25, "playSounds": false, "itemPenaltyMode": "ONE", "enabledDecks": ["jlpt_n4"]}
				""", StandardCharsets.UTF_8);

		assertTrue(config.reload().isEmpty());
		assertSame(sameReference, config);
		assertEquals(25, config.timeLimitSeconds);
		assertFalse(config.playSounds);
		assertEquals(ItemPenaltyMode.ONE, config.itemPenaltyMode);
		assertEquals(List.of("jlpt_n4"), config.enabledDecks);
		// Keys missing from the file go back to their defaults
		assertEquals(180, config.minIntervalSeconds);
	}

	@Test
	void reloadClampsOutOfRangeValues() throws IOException {
		Path file = dir.resolve("config.json");
		VocabCraftConfig config = VocabCraftConfig.load(file);
		Files.writeString(file, "{\"timeLimitSeconds\": 9999, \"minIntervalSeconds\": 1}", StandardCharsets.UTF_8);

		assertTrue(config.reload().isEmpty());
		assertEquals(VocabCraftConfig.MAX_TIME_LIMIT, config.timeLimitSeconds);
		assertEquals(VocabCraftConfig.MIN_INTERVAL_LIMIT, config.minIntervalSeconds);
	}

	@Test
	void brokenFileKeepsCurrentSettingsAndIsNotOverwritten() throws IOException {
		Path file = dir.resolve("config.json");
		VocabCraftConfig config = VocabCraftConfig.load(file);
		config.timeLimitSeconds = 30;
		String broken = "{\"timeLimitSeconds\": 20,";
		Files.writeString(file, broken, StandardCharsets.UTF_8);

		assertTrue(config.reload().isPresent());
		assertEquals(30, config.timeLimitSeconds);
		assertEquals(broken, Files.readString(file, StandardCharsets.UTF_8));
	}
}
