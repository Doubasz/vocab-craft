package com.ferhat.vocabcraft.vocab;

import com.google.gson.GsonBuilder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns an Anki export ("Notes in Plain Text", or any CSV / TSV) into a Vocab Craft deck.
 *
 * <ul>
 *   <li>Anki's header lines ({@code #separator:tab}, {@code #html:true}…) are read and skipped.</li>
 *   <li>The separator is tab, comma, semicolon or pipe; fields can be quoted like CSV.</li>
 *   <li>HTML tags, {@code [sound:…]} and HTML entities are removed.</li>
 *   <li>Anki furigana ({@code 食[た]べる}, {@code 日本[にほん] 語[ご]}) gives both the kanji and the kana.</li>
 *   <li>Columns are detected (kana / kanji / English) unless a mapping is given.</li>
 * </ul>
 * Rows without a kana reading or an English meaning are skipped and counted. Pure Java, no Minecraft code.
 */
public final class AnkiImporter {
	private static final Pattern KANA_ONLY = Pattern.compile("^[\\u3040-\\u30ffー]+$");
	private static final Pattern HAS_KANJI = Pattern.compile("[\\u3400-\\u4dbf\\u4e00-\\u9fff々]");
	private static final Pattern HAS_KANA = Pattern.compile("[\\u3040-\\u30ff]");
	private static final Pattern HAS_LATIN = Pattern.compile("[A-Za-z]");
	private static final Pattern FURIGANA = Pattern.compile("\\[[\\u3040-\\u30ffー]+]");
	private static final Pattern SOUND = Pattern.compile("\\[sound:[^]]*]");
	private static final Pattern LINE_BREAK_TAG = Pattern.compile("(?i)<br\\s*/?>|</?(div|p|li)[^>]*>");
	private static final Pattern TAG = Pattern.compile("<[^>]*>");
	private static final Pattern NOTES = Pattern.compile("\\s*\\([^)]*\\)");
	private static final Pattern MEANING_SEPARATORS = Pattern.compile("[;,/]");
	private static final Pattern WHITESPACE = Pattern.compile("\\s+");
	private static final Map<String, String> ENTITIES = Map.of(
			"&nbsp;", " ", "&amp;", "&", "&lt;", "<", "&gt;", ">", "&quot;", "\"", "&#39;", "'", "&apos;", "'");
	/** Rows looked at to detect the columns. */
	private static final int SAMPLE_ROWS = 200;

	private AnkiImporter() {
	}

	/** Which column (0-based) holds what. {@code kanji} may be -1 (no written form column). */
	public record Columns(int kanji, int kana, int en) {
		/** 1-based, as the player types it: "kanji=1 kana=2 en=3". */
		public String describe() {
			return (kanji >= 0 ? "kanji=" + (kanji + 1) + " " : "") + "kana=" + (kana + 1) + " en=" + (en + 1);
		}
	}

	public record Word(String kanji, String kana, List<String> en) {
	}

	/**
	 * @param skipped rows that had no reading or no meaning (including a header row)
	 * @param merged  rows that repeated a word already imported (their meanings were added to it)
	 */
	public record Result(List<Word> words, Columns columns, int skipped, int merged) {
	}

	/**
	 * Parses an "kanji=1 kana=2 en=3" mapping (1-based; kanji optional; order free).
	 *
	 * @throws IllegalArgumentException if it can't be read or kana / en is missing
	 */
	public static Columns parseColumns(String mapping) {
		Map<String, Integer> found = new LinkedHashMap<>();
		for (String part : WHITESPACE.split(mapping.strip())) {
			String[] keyValue = part.split("=", 2);
			String key = keyValue[0].toLowerCase(Locale.ROOT);
			if (keyValue.length != 2 || !Set.of("kanji", "kana", "en").contains(key) || !keyValue[1].matches("[1-9][0-9]*")) {
				throw new IllegalArgumentException("Can't read '" + part + "'. Use for example: kanji=1 kana=2 en=3");
			}
			found.put(key, Integer.parseInt(keyValue[1]) - 1);
		}
		if (!found.containsKey("kana") || !found.containsKey("en")) {
			throw new IllegalArgumentException("Give at least kana=<column> and en=<column>");
		}
		return new Columns(found.getOrDefault("kanji", -1), found.get("kana"), found.get("en"));
	}

	/**
	 * Reads the export and builds the words.
	 *
	 * @param columns the column mapping, or empty to detect it
	 * @throws IOException              if reading fails
	 * @throws IllegalArgumentException if the file has no rows, or the columns can't be detected
	 */
	public static Result read(Reader reader, Optional<Columns> columns) throws IOException {
		List<String> lines = new ArrayList<>();
		Character separator = null;
		try (BufferedReader buffered = new BufferedReader(reader)) {
			String line;
			while ((line = buffered.readLine()) != null) {
				if (lines.isEmpty() && line.startsWith("﻿")) {
					line = line.substring(1); // byte order mark
				}
				if (line.startsWith("#")) {
					// Anki header: "#separator:tab", "#html:true", "#columns:..."
					if (line.toLowerCase(Locale.ROOT).startsWith("#separator:")) {
						separator = separatorNamed(line.substring("#separator:".length()).strip());
					}
					continue;
				}
				if (!line.isBlank()) {
					lines.add(line);
				}
			}
		}
		if (lines.isEmpty()) {
			throw new IllegalArgumentException("The file has no rows");
		}
		char sep = separator != null ? separator : guessSeparator(lines);
		List<List<String>> rows = new ArrayList<>(lines.size());
		for (String line : lines) {
			rows.add(splitRow(line, sep).stream().map(AnkiImporter::clean).toList());
		}
		Columns mapping = columns.orElseGet(() -> detectColumns(rows));
		return build(rows, mapping);
	}

	/** Deck JSON in the format {@link VocabRepository} reads. */
	public static String toDeckJson(String title, String source, List<Word> words) {
		Map<String, Object> deck = new LinkedHashMap<>();
		deck.put("title", title);
		deck.put("source", source);
		List<Map<String, Object>> list = new ArrayList<>();
		for (Word word : words) {
			Map<String, Object> json = new LinkedHashMap<>();
			if (word.kanji() != null) {
				json.put("kanji", word.kanji());
			}
			json.put("kana", word.kana());
			json.put("en", word.en());
			list.add(json);
		}
		deck.put("words", list);
		return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(deck);
	}

	private static Result build(List<List<String>> rows, Columns columns) {
		Map<String, Word> words = new LinkedHashMap<>();
		int skipped = 0;
		int merged = 0;
		for (List<String> row : rows) {
			Optional<Word> word = toWord(row, columns);
			if (word.isEmpty()) {
				skipped++;
				continue;
			}
			Word w = word.get();
			String key = (w.kanji() != null ? w.kanji() : "") + "|" + w.kana();
			Word existing = words.get(key);
			if (existing == null) {
				words.put(key, w);
			} else {
				Set<String> en = new LinkedHashSet<>(existing.en());
				en.addAll(w.en());
				words.put(key, new Word(w.kanji(), w.kana(), List.copyOf(en)));
				merged++;
			}
		}
		return new Result(List.copyOf(words.values()), columns, skipped, merged);
	}

	private static Optional<Word> toWord(List<String> row, Columns columns) {
		String kanjiCell = cell(row, columns.kanji());
		String kanaCell = cell(row, columns.kana());
		String kanji = null;
		String kana = null;
		if (!kanjiCell.isEmpty()) {
			if (FURIGANA.matcher(kanjiCell).find()) {
				kanji = furiganaBase(kanjiCell);
				kana = furiganaReading(kanjiCell);
			} else {
				kanji = kanjiCell;
			}
		}
		if (!kanaCell.isEmpty()) {
			String reading = FURIGANA.matcher(kanaCell).find() ? furiganaReading(kanaCell) : kanaCell;
			reading = reading.replace(" ", "");
			if (KANA_ONLY.matcher(reading).matches()) {
				kana = reading;
			} else if (kanji == null && HAS_KANJI.matcher(reading).find()) {
				// The "kana" column holds the written form: use it as kanji, the reading must come from elsewhere
				kanji = reading;
			}
		}
		if (kana == null || !KANA_ONLY.matcher(kana).matches()) {
			return Optional.empty();
		}
		if (kanji != null) {
			kanji = kanji.replace(" ", "");
			if (kanji.isEmpty() || kanji.equals(kana) || KANA_ONLY.matcher(kanji).matches() || !HAS_KANJI.matcher(kanji).find()) {
				kanji = null; // kana-only word
			}
		}
		List<String> en = meanings(cell(row, columns.en()));
		if (en.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(new Word(kanji, kana, en));
	}

	/**
	 * "to eat, to consume (formal)" → ["to eat, to consume (formal)", "to eat", "to consume"]:
	 * the whole text is what is asked, each part is also accepted.
	 */
	static List<String> meanings(String text) {
		String full = text.replace(" ; ", "; ").strip();
		if (full.isEmpty() || !HAS_LATIN.matcher(full).find()) {
			return List.of();
		}
		Set<String> meanings = new LinkedHashSet<>();
		meanings.add(full);
		for (String part : splitOutsideParentheses(full)) {
			String plain = NOTES.matcher(part).replaceAll("").strip();
			if (!plain.isEmpty()) {
				meanings.add(plain);
			}
		}
		return List.copyOf(meanings);
	}

	private static List<String> splitOutsideParentheses(String text) {
		List<String> parts = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		int depth = 0;
		for (char c : text.toCharArray()) {
			if (c == '(') {
				depth++;
			} else if (c == ')') {
				depth = Math.max(0, depth - 1);
			}
			if (depth == 0 && MEANING_SEPARATORS.matcher(String.valueOf(c)).matches()) {
				parts.add(current.toString());
				current.setLength(0);
			} else {
				current.append(c);
			}
		}
		parts.add(current.toString());
		return parts;
	}

	/** "日本[にほん] 語[ご]" → "日本語": the text without the readings. */
	static String furiganaBase(String text) {
		return FURIGANA.matcher(text).replaceAll("").replace(" ", "");
	}

	/**
	 * "食[た]べる" → "たべる", "日本[にほん] 語[ご]" → "にほんご". As in Anki, a reading replaces the kanji just
	 * before the bracket (back to the previous space); kana written before those kanji is kept, so
	 * "お茶[ちゃ]" → "おちゃ" and "食[た]べ物[もの]" → "たべもの".
	 */
	static String furiganaReading(String text) {
		StringBuilder reading = new StringBuilder();
		for (String piece : text.split(" ")) {
			Matcher matcher = FURIGANA.matcher(piece);
			int end = 0;
			while (matcher.find()) {
				String group = matcher.group();
				reading.append(kanaPrefix(piece.substring(end, matcher.start())));
				reading.append(group, 1, group.length() - 1);
				end = matcher.end();
			}
			reading.append(piece.substring(end));
		}
		return reading.toString();
	}

	/** The kana at the start of a run (okurigana before the next kanji+reading). */
	private static String kanaPrefix(String text) {
		int i = 0;
		while (i < text.length() && KANA_ONLY.matcher(String.valueOf(text.charAt(i))).matches()) {
			i++;
		}
		return text.substring(0, i);
	}

	/** Guesses which column is which from the first rows. */
	static Columns detectColumns(List<List<String>> rows) {
		int width = rows.stream().mapToInt(List::size).max().orElse(0);
		int sample = Math.min(rows.size(), SAMPLE_ROWS);
		int[] kanaOnly = new int[width];
		int[] kanji = new int[width];
		int[] furigana = new int[width];
		int[] latin = new int[width];
		for (List<String> row : rows.subList(0, sample)) {
			for (int column = 0; column < row.size(); column++) {
				String value = row.get(column);
				if (value.isEmpty()) {
					continue;
				}
				if (KANA_ONLY.matcher(value.replace(" ", "")).matches()) {
					kanaOnly[column]++;
				}
				if (HAS_KANJI.matcher(value).find()) {
					kanji[column]++;
				}
				if (FURIGANA.matcher(value).find()) {
					furigana[column]++;
				}
				if (HAS_LATIN.matcher(value).find() && !HAS_KANA.matcher(value).find() && !HAS_KANJI.matcher(value).find()) {
					latin[column]++;
				}
			}
		}
		int en = best(latin, -1, -1);
		int half = Math.max(1, sample / 2);
		if (en < 0 || latin[en] < half) {
			throw new IllegalArgumentException("Couldn't find the English column. Give the columns, e.g. kanji=1 kana=2 en=3");
		}
		int kana = best(kanaOnly, en, -1);
		int furi = best(furigana, en, -1);
		boolean kanaColumn = kana >= 0 && kanaOnly[kana] >= half;
		boolean furiganaColumn = furi >= 0 && furigana[furi] >= Math.max(1, sample / 3);
		if (!kanaColumn && !furiganaColumn) {
			throw new IllegalArgumentException("Couldn't find a kana reading column. Give the columns, e.g. kanji=1 kana=2 en=3");
		}
		if (!kanaColumn) {
			return new Columns(furi, furi, en); // furigana gives both
		}
		int written = furiganaColumn && furi != kana ? furi : best(kanji, en, kana);
		return new Columns(written >= 0 && kanji[written] > 0 ? written : -1, kana, en);
	}

	private static int best(int[] counts, int excludeA, int excludeB) {
		int best = -1;
		for (int i = 0; i < counts.length; i++) {
			if (i != excludeA && i != excludeB && counts[i] > 0 && (best < 0 || counts[i] > counts[best])) {
				best = i;
			}
		}
		return best;
	}

	private static String cell(List<String> row, int column) {
		return column >= 0 && column < row.size() ? row.get(column) : "";
	}

	/** Removes HTML, sounds and entities; line breaks become "; " (separate meanings). */
	static String clean(String value) {
		String text = SOUND.matcher(value).replaceAll("");
		text = LINE_BREAK_TAG.matcher(text).replaceAll("; ");
		text = TAG.matcher(text).replaceAll("");
		for (Map.Entry<String, String> entity : ENTITIES.entrySet()) {
			text = text.replace(entity.getKey(), entity.getValue());
		}
		text = WHITESPACE.matcher(text).replaceAll(" ").strip();
		// Line breaks at the start or end, or doubled, leave stray separators
		text = text.replaceAll("^(;\\s*)+|(\\s*;)+$", "").replaceAll("(;\\s*){2,}", "; ");
		return text.strip();
	}

	/** Splits one line, with CSV quoting: "a, b",c → [a, b] [c]; "" inside quotes is a quote. */
	static List<String> splitRow(String line, char separator) {
		List<String> fields = new ArrayList<>();
		StringBuilder field = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (quoted) {
				if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
					field.append('"');
					i++;
				} else if (c == '"') {
					quoted = false;
				} else {
					field.append(c);
				}
			} else if (c == '"' && field.isEmpty()) {
				quoted = true;
			} else if (c == separator) {
				fields.add(field.toString());
				field.setLength(0);
			} else {
				field.append(c);
			}
		}
		fields.add(field.toString());
		return fields;
	}

	private static char guessSeparator(List<String> lines) {
		String first = lines.getFirst();
		if (first.indexOf('\t') >= 0) {
			return '\t';
		}
		long semicolons = first.chars().filter(c -> c == ';').count();
		long commas = first.chars().filter(c -> c == ',').count();
		long pipes = first.chars().filter(c -> c == '|').count();
		if (pipes > commas && pipes > semicolons) {
			return '|';
		}
		return semicolons > commas ? ';' : ',';
	}

	private static Character separatorNamed(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "tab", "\t" -> '\t';
			case "comma", "," -> ',';
			case "semicolon", ";" -> ';';
			case "pipe", "|" -> '|';
			case "space", " " -> ' ';
			default -> name.isEmpty() ? null : name.charAt(0);
		};
	}
}
