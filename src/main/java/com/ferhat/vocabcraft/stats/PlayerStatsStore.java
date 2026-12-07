package com.ferhat.vocabcraft.stats;

import com.ferhat.vocabcraft.VocabCraftMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Player stats of the world that is running, one file per player: {@code <world>/vocabcraft/players/<uuid>.json}.
 * Stats are loaded when first needed, saved after every change and dropped from memory when the player leaves.
 * Only used on the server thread.
 */
public final class PlayerStatsStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private Path directory;
	private final Map<UUID, PlayerStats> loaded = new HashMap<>();

	/** Called when a world starts: stats are read from and written to {@code directory}. */
	public void open(Path directory) {
		this.directory = directory;
		loaded.clear();
	}

	/** Called when the world stops (singleplayer can open another world afterwards). */
	public void close() {
		loaded.keySet().forEach(this::save);
		loaded.clear();
		directory = null;
	}

	/** The player's stats, loaded from disk the first time. Empty stats if no world is open. */
	public PlayerStats get(UUID player) {
		if (directory == null) {
			return new PlayerStats();
		}
		return loaded.computeIfAbsent(player, this::read);
	}

	public void save(UUID player) {
		PlayerStats stats = loaded.get(player);
		if (stats == null || directory == null) {
			return;
		}
		Path file = file(player);
		try {
			Files.createDirectories(directory);
			// Write to a temporary file first so a crash mid-write never leaves a half-written file.
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				GSON.toJson(stats, writer);
			}
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			VocabCraftMod.LOGGER.error("Could not save stats to {}", file, e);
		}
	}

	/** Saves and forgets a player who left. */
	public void unload(UUID player) {
		save(player);
		loaded.remove(player);
	}

	private PlayerStats read(UUID player) {
		Path file = file(player);
		PlayerStats stats = null;
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				stats = GSON.fromJson(reader, PlayerStats.class);
			} catch (IOException | JsonParseException e) {
				VocabCraftMod.LOGGER.error("Could not read stats from {}, starting from zero", file, e);
				backUp(file);
			}
		}
		if (stats == null) {
			stats = new PlayerStats();
		}
		stats.sanitize();
		return stats;
	}

	/** Keeps a broken file as .broken so it isn't overwritten by fresh stats. */
	private static void backUp(Path file) {
		try {
			Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			VocabCraftMod.LOGGER.error("Could not back up {}", file, e);
		}
	}

	private Path file(UUID player) {
		return directory.resolve(player + ".json");
	}
}
