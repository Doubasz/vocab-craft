package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.VocabCraftMod;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Every word list the mod quizzes on: the decks and the item names. Loaded at startup and swapped as a whole
 * by {@code /vocabcraft reload}, so the rest of the mod always reads the current lists through this holder.
 * Only used on the server thread.
 */
public final class VocabData {
	public static final String GAME_ITEM_NAMES_FILE = "items_vanilla.json";
	public static final String DECKS_DIR = "decks";
	public static final String IMPORT_DIR = "import";
	private static final Pattern IMPORTABLE = Pattern.compile("(?i).+[.](txt|csv|tsv)");

	private final Path configDir;
	private VocabRepository vocab;
	private ItemDictionary curatedItems;
	private ItemDictionary allItems;
	private ItemDictionary mobs;

	private VocabData(Path configDir) {
		this.configDir = configDir;
	}

	/** Loads everything from the bundled resources and {@code configDir}. Problems are logged, never thrown. */
	public static VocabData load(Path configDir) {
		VocabData data = new VocabData(configDir);
		data.reload();
		try {
			Files.createDirectories(data.importDir()); // so players can find where Anki exports go
		} catch (IOException e) {
			VocabCraftMod.LOGGER.warn("Could not create {}", data.importDir(), e);
		}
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

		this.mobs = ItemDictionary.loadMobs();
		this.curatedItems = curated;
		this.allItems = all;
		this.vocab = repository;
		return problems;
	}

	/**
	 * What an Anki import did.
	 *
	 * @param replaced an earlier import with the same deck id was overwritten
	 */
	public record ImportReport(String deckId, int words, int skipped, int merged, AnkiImporter.Columns columns,
							   boolean replaced) {
	}

	/** Folder players drop Anki exports into: config/vocabcraft/import/. */
	public Path importDir() {
		return configDir.resolve(IMPORT_DIR);
	}

	/** Exports waiting in {@link #importDir()}, for command suggestions. */
	public List<String> importableFiles() {
		Path dir = importDir();
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(Files::isRegularFile)
					.map(file -> file.getFileName().toString())
					.filter(name -> IMPORTABLE.matcher(name).matches())
					.sorted()
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	/**
	 * Converts an Anki export from {@link #importDir()} into config/vocabcraft/decks/&lt;id&gt;.json, then reloads.
	 * The deck id comes from the file name ("Core 2k.txt" → "core_2k").
	 *
	 * @param fileName a file name in the import folder (no folders)
	 * @param columns  the column mapping, or empty to detect it
	 * @throws IllegalArgumentException with a message for the player (missing file, columns not found, no words)
	 * @throws IOException              if the file can't be read or the deck can't be written
	 */
	public ImportReport importAnki(String fileName, Optional<AnkiImporter.Columns> columns) throws IOException {
		Path dir = importDir();
		Path file = dir.resolve(fileName).normalize();
		if (fileName.contains("/") || fileName.contains("\\") || !file.getParent().equals(dir.normalize())) {
			throw new IllegalArgumentException("Give just a file name from config/vocabcraft/" + IMPORT_DIR + "/");
		}
		if (!Files.isRegularFile(file)) {
			throw new IllegalArgumentException("No file '" + fileName + "' in config/vocabcraft/" + IMPORT_DIR + "/");
		}
		AnkiImporter.Result result;
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			result = AnkiImporter.read(reader, columns);
		}
		if (result.words().isEmpty()) {
			throw new IllegalArgumentException("No words found with columns " + result.columns().describe()
					+ " (" + result.skipped() + " rows skipped). Give the right columns, e.g. kanji=1 kana=2 en=3");
		}
		String title = fileName.replaceFirst("\\.[^.]+$", "");
		String deckId = deckId(title);
		Path deckFile = configDir.resolve(DECKS_DIR).resolve(deckId + ".json");
		boolean replaced = Files.exists(deckFile);
		Files.createDirectories(deckFile.getParent());
		Files.writeString(deckFile, AnkiImporter.toDeckJson(title, "Anki import: " + fileName, result.words()),
				StandardCharsets.UTF_8);
		reload();
		return new ImportReport(deckId, result.words().size(), result.skipped(), result.merged(), result.columns(), replaced);
	}

	/** "Core 2k (Anki).txt" title → "core_2k_anki"; never a bundled deck id. */
	static String deckId(String title) {
		String id = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
		if (id.isEmpty()) {
			id = "anki";
		}
		return VocabRepository.BUNDLED_DECKS.contains(id) ? "my_" + id : id;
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

	/** Mob names, keyed by entity type id ("minecraft:zombie"). */
	public ItemDictionary mobs() {
		return mobs;
	}

	/** True if the generated game item names file was found, i.e. {@code itemNames all} adds more than the curated list. */
	public boolean gameItemNamesAvailable() {
		return allItems.entries().size() > curatedItems.entries().size();
	}

	public int wordCount() {
		return vocab.decks().stream().mapToInt(deck -> deck.words().size()).sum();
	}
}
