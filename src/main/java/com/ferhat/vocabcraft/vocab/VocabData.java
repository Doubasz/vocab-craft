package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.VocabCraftMod;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Every word list the mod quizzes on: the decks and the item names. Loaded at startup and swapped as a whole
 * by {@code /vocabcraft reload}, so the rest of the mod always reads the current lists through this holder.
 * Only used on the server thread.
 */
public final class VocabData {
	public static final String GAME_ITEM_NAMES_FILE = "items_vanilla.json";
	public static final String DECKS_DIR = "decks";

	private final Path configDir;
	private VocabRepository vocab;
	private ItemDictionary curatedItems;
	private ItemDictionary allItems;

	private VocabData(Path configDir) {
		this.configDir = configDir;
	}

	/** Loads everything from the bundled resources and {@code configDir}. Problems are logged, never thrown. */
	public static VocabData load(Path configDir) {
		VocabData data = new VocabData(configDir);
		data.reload();
		return data;
	}

	/**
	 * Reloads the decks and item names from disk.
	 *
	 * @return the problems found (broken deck files, unreadable item names file); already logged
	 */
	public List<String> reload() {
		List<String> problems = new ArrayList<>();
		ItemDictionary curated = ItemDictionary.loadCurated();
		ItemDictionary all = curated;
		Path gameNames = configDir.resolve(GAME_ITEM_NAMES_FILE);
		try {
			all = ItemDictionary.loadAll(gameNames);
			if (all.entries().size() > curated.entries().size()) {
				VocabCraftMod.LOGGER.info("Loaded game item names from {}", gameNames);
			}
		} catch (IOException | RuntimeException e) {
			VocabCraftMod.LOGGER.error("Could not read {}, using the curated item names only", gameNames, e);
			problems.add(GAME_ITEM_NAMES_FILE + ": " + e.getMessage());
		}
		VocabRepository repository = VocabRepository.load(configDir.resolve(DECKS_DIR));
		repository.errors().forEach(error -> VocabCraftMod.LOGGER.error("Deck not loaded: {}", error));
		problems.addAll(repository.errors());

		this.curatedItems = curated;
		this.allItems = all;
		this.vocab = repository;
		return problems;
	}

	public VocabRepository vocab() {
		return vocab;
	}

	public ItemDictionary curatedItems() {
		return curatedItems;
	}

	public ItemDictionary allItems() {
		return allItems;
	}

	/** True if the generated game item names file was found, i.e. {@code itemNames all} adds more than the curated list. */
	public boolean gameItemNamesAvailable() {
		return allItems.entries().size() > curatedItems.entries().size();
	}

	public int wordCount() {
		return vocab.decks().stream().mapToInt(deck -> deck.words().size()).sum();
	}
}
