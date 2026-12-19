package com.ferhat.vocabcraft.vocab;

import com.ferhat.vocabcraft.language.Language;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.language.Languages;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/**
 * All known decks: the bundled JLPT decks plus custom decks from config/vocabcraft/decks/*.json.
 *
 * <p>Deck JSON: {@code {"id", "title", "order"?, "words": [{"id", "kanji"?, "kana"?, "alt"?, "romaji"?, "en"?,
 * "fr"?, "es"?, "de"?}]}}. {@code "order": "easiest-first"} means the words are listed from easiest to hardest. A word has Japanese if it has a kana reading (romaji is generated when missing), and one
 * list of forms per other language it is in, the main one first. A word needs at least one language; it is
 * only asked to players whose two languages it has.
 */
public final class VocabRepository {
	public static final List<String> BUNDLED_DECKS = List.of("jlpt_n5", "jlpt_n4", "jlpt_n3", "jlpt_n2", "jlpt_n1",
			"words_1", "words_2", "words_3", "words_4", "words_5");
	/** The decks with every language, used when a language pair has no words in the enabled decks. */
	public static final List<String> MULTILINGUAL_DECKS = List.of("words_1", "words_2", "words_3", "words_4", "words_5");
	private static final String EASIEST_FIRST = "easiest-first";
	private static final String BUNDLED_PATH = "/vocabcraft/decks/%s.json";

	private final Map<String, Deck> decks = new LinkedHashMap<>();
	/** Per deck and language ("jlpt_n5|en"): comparison key of a form → words with that form. */
	private final Map<String, Map<String, List<VocabEntry>>> meaningIndex = new ConcurrentHashMap<>();
	/** Per deck and language pair ("jlpt_n5|en>ja"): the deck's words that are in both languages. */
	private final Map<String, Deck> pairDecks = new ConcurrentHashMap<>();
	private final List<String> errors = new ArrayList<>();

	/** Loads the bundled decks, then every *.json in {@code customDir} (if it exists). */
	public static VocabRepository load(Path customDir) {
		VocabRepository repository = new VocabRepository();
		for (String id : BUNDLED_DECKS) {
			try (InputStream in = VocabRepository.class.getResourceAsStream(BUNDLED_PATH.formatted(id))) {
				if (in == null) {
					repository.errors.add("Missing bundled deck " + id);
					continue;
				}
				repository.add(parse(new InputStreamReader(in, StandardCharsets.UTF_8), id));
			} catch (IOException | RuntimeException e) {
				repository.errors.add("Bundled deck " + id + ": " + e.getMessage());
			}
		}
		if (customDir != null && Files.isDirectory(customDir)) {
			try (DirectoryStream<Path> files = Files.newDirectoryStream(customDir, "*.json")) {
				for (Path file : files) {
					String fallbackId = file.getFileName().toString().replaceFirst("\\.json$", "");
					try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
						repository.add(parse(reader, fallbackId));
					} catch (IOException | RuntimeException e) {
						// A broken custom deck must not stop the mod: skip it and report.
						repository.errors.add(file.getFileName() + ": " + e.getMessage());
					}
				}
			} catch (IOException e) {
				repository.errors.add("Could not list " + customDir + ": " + e.getMessage());
			}
		}
		return repository;
	}

	/**
	 * Parses one deck.
	 *
	 * @param fallbackId id used when the file has none (the file name for custom decks)
	 * @throws JsonParseException       on malformed JSON
	 * @throws IllegalArgumentException on a word in fewer than two languages
	 */
	public static Deck parse(Reader reader, String fallbackId) {
		DeckJson json = new Gson().fromJson(reader, DeckJson.class);
		if (json == null || json.words == null) {
			throw new IllegalArgumentException("deck has no \"words\" list");
		}
		String id = json.id != null ? json.id : fallbackId;
		List<VocabEntry> words = new ArrayList<>(json.words.size());
		for (WordJson word : json.words) {
			Map<String, List<String>> latin = new LinkedHashMap<>();
			latin.put(Languages.ENGLISH_CODE, word.en);
			latin.put(Languages.FRENCH_CODE, word.fr);
			latin.put(Languages.SPANISH_CODE, word.es);
			latin.put(Languages.GERMAN_CODE, word.de);
			String wordId = word.id != null ? word.id : defaultId(word);
			if (wordId == null) {
				throw new IllegalArgumentException("a word has no language (needs \"kana\", \"en\", \"fr\", \"es\" or \"de\")");
			}
			VocabEntry entry = VocabEntry.fromFields(wordId, word.kanji, word.kana, word.romaji, word.alt, latin);
			if (entry.terms().size() < 2) {
				throw new IllegalArgumentException("word " + wordId + " needs at least two languages to be asked");
			}
			words.add(entry);
		}
		return new Deck(id, json.title != null ? json.title : id, words, EASIEST_FIRST.equals(json.order));
	}

	/** "食べる|たべる" for Japanese words (as before languages were added), else the first form ("cat"). */
	private static String defaultId(WordJson word) {
		if (word.kana != null) {
			return (word.kanji != null ? word.kanji : word.kana) + "|" + word.kana;
		}
		for (List<String> forms : List.of(nonNull(word.en), nonNull(word.fr), nonNull(word.es), nonNull(word.de))) {
			if (!forms.isEmpty()) {
				return forms.getFirst();
			}
		}
		return null;
	}

	private static List<String> nonNull(List<String> list) {
		return list == null ? List.of() : list;
	}

	private void add(Deck deck) {
		decks.put(deck.id(), deck);
	}

	/** The words of a deck that exist in both languages of the pair (cached). */
	public Deck forPair(Deck deck, LanguagePair pair) {
		return pairDecks.computeIfAbsent(deck.id() + "|" + pair, key -> new Deck(deck.id(), deck.title(),
				deck.words().stream().filter(word -> word.has(pair.known().code(), pair.target().code())).toList(),
				deck.ordered()));
	}

	/** How many words of these decks exist in both languages of the pair. */
	public int wordCount(Collection<String> deckIds, LanguagePair pair) {
		int words = 0;
		for (String deckId : deckIds) {
			Deck deck = decks.get(deckId);
			if (deck != null) {
				words += forPair(deck, pair).words().size();
			}
		}
		return words;
	}

	/**
	 * The decks to draw from for a pair: the enabled ones, or the multilingual decks if the enabled decks have no
	 * word in both languages (a player learning French on a server set up for Japanese).
	 */
	public List<String> decksFor(List<String> enabledDecks, LanguagePair pair) {
		if (wordCount(enabledDecks, pair) > 0) {
			return enabledDecks;
		}
		return wordCount(MULTILINGUAL_DECKS, pair) > 0 ? MULTILINGUAL_DECKS : enabledDecks;
	}

	/**
	 * The decks, limited to the pair's words, from easiest to hardest: bundled decks by level (jlpt_n5 before
	 * jlpt_n4, words_1 before words_2), then custom decks in the order they were enabled. Empty decks are left out.
	 * New words are introduced from the first deck that still has some.
	 */
	public List<Deck> progression(Collection<String> deckIds, LanguagePair pair) {
		return deckIds.stream()
				.distinct()
				.map(decks::get)
				.filter(deck -> deck != null)
				.sorted(java.util.Comparator.comparingInt(deck -> BUNDLED_DECKS.contains(deck.id())
						? BUNDLED_DECKS.indexOf(deck.id()) : BUNDLED_DECKS.size()))
				.map(deck -> forPair(deck, pair))
				.filter(deck -> !deck.words().isEmpty())
				.toList();
	}

	/** Language codes used by at least one word of the deck, Japanese first. */
	public static Set<String> languages(Deck deck) {
		Set<String> codes = new TreeSet<>((a, b) -> a.equals(b) ? 0
				: a.equals(Languages.JAPANESE_CODE) ? -1 : b.equals(Languages.JAPANESE_CODE) ? 1 : a.compareTo(b));
		deck.words().forEach(word -> codes.addAll(word.terms().keySet()));
		return codes;
	}

	public Optional<Deck> deck(String id) {
		return Optional.ofNullable(decks.get(id));
	}

	public Collection<Deck> decks() {
		return decks.values();
	}

	/** Problems found while loading (broken or missing decks), to log or show once. */
	public List<String> errors() {
		return errors;
	}

	/**
	 * Picks a random word: first a random enabled deck, then a random word in it, so a small level
	 * is not drowned out by a big one (N5 + N1 → about half the words from each).
	 */
	public Optional<DeckWord> randomWord(Collection<String> enabledDecks, RandomGenerator random) {
		return randomWord(enabledDecks, random,
				(deck, r) -> Optional.of(deck.words().get(r.nextInt(deck.words().size()))), LanguagePair.DEFAULT);
	}

	/** Chooses the word inside the deck that was picked, e.g. by spaced repetition. */
	@FunctionalInterface
	public interface WordChooser {
		Optional<VocabEntry> choose(Deck deck, RandomGenerator random);
	}

	/**
	 * Like {@link #randomWord(Collection, RandomGenerator)}, with {@code chooser} picking the word in the deck,
	 * among the words that exist in both languages of {@code pair}. Decks with no such word are skipped.
	 */
	public Optional<DeckWord> randomWord(Collection<String> enabledDecks, RandomGenerator random, WordChooser chooser,
										 LanguagePair pair) {
		List<Deck> candidates = enabledDecks.stream()
				.map(decks::get)
				.filter(deck -> deck != null)
				.map(deck -> forPair(deck, pair))
				.filter(deck -> !deck.words().isEmpty())
				.toList();
		if (candidates.isEmpty()) {
			return Optional.empty();
		}
		Deck deck = candidates.get(random.nextInt(candidates.size()));
		return chooser.choose(deck, random).map(entry -> new DeckWord(deck.id(), entry));
	}

	/** Synonyms for English speakers learning Japanese, see {@link #synonyms(VocabEntry, Collection, LanguagePair)}. */
	public List<VocabEntry> synonyms(VocabEntry word, Collection<String> enabledDecks) {
		return synonyms(word, enabledDecks, LanguagePair.DEFAULT);
	}

	/** Synonyms when translating into the target language, see {@link #synonyms(VocabEntry, Collection, Language, Language)}. */
	public List<VocabEntry> synonyms(VocabEntry word, Collection<String> enabledDecks, LanguagePair pair) {
		return synonyms(word, enabledDecks, pair.known(), pair.target());
	}

	/**
	 * Other words in the enabled decks that share the word's prompt (its main form in {@code promptLanguage}),
	 * e.g. 青い for 青 ("blue"), or "large" for "big" when the prompt is 大きい. Their forms in
	 * {@code answerLanguage} are accepted too, since the player cannot know which of them was meant.
	 */
	public List<VocabEntry> synonyms(VocabEntry word, Collection<String> enabledDecks, Language promptLanguage,
									 Language answerLanguage) {
		Optional<Term> prompt = word.term(promptLanguage.code());
		if (prompt.isEmpty()) {
			return List.of();
		}
		String key = promptLanguage.key(prompt.get().written());
		Set<VocabEntry> result = new LinkedHashSet<>();
		for (String deckId : enabledDecks) {
			Deck deck = decks.get(deckId);
			if (deck != null) {
				result.addAll(index(deck, promptLanguage).getOrDefault(key, List.of()));
			}
		}
		result.remove(word);
		result.removeIf(other -> !other.has(answerLanguage.code()));
		return List.copyOf(result);
	}

	/** Comparison key of every form in {@code language} → words with that form, for one deck (cached). */
	private Map<String, List<VocabEntry>> index(Deck deck, Language language) {
		return meaningIndex.computeIfAbsent(deck.id() + "|" + language.code(), cacheKey -> {
			Map<String, List<VocabEntry>> index = new HashMap<>();
			for (VocabEntry word : deck.words()) {
				word.term(language.code()).ifPresent(term -> {
					for (String form : term.forms()) {
						index.computeIfAbsent(language.key(form), key -> new ArrayList<>()).add(word);
					}
				});
			}
			return index;
		});
	}

	/** "(my) older sister (humble)" → "older sister": notes dropped, then normalized like an answer. */
	static String meaningKey(String meaning) {
		return Languages.ENGLISH.key(meaning);
	}

	private static final class DeckJson {
		String id;
		String title;
		String order;
		List<WordJson> words;
	}

	private static final class WordJson {
		String id;
		String kanji;
		String kana;
		List<String> alt;
		List<String> romaji;
		List<String> en;
		List<String> fr;
		List<String> es;
		List<String> de;
	}
}
