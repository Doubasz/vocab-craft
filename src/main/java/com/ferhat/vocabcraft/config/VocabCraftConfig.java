package com.ferhat.vocabcraft.config;

import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.language.Languages;
import com.ferhat.vocabcraft.VocabCraftMod;
import com.ferhat.vocabcraft.challenge.HintMode;
import com.ferhat.vocabcraft.penalty.ItemPenaltyMode;
import com.ferhat.vocabcraft.vocab.ItemNames;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Mod settings, stored in config/vocabcraft/config.json and editable with /vocabcraft config.
 * Field names are the JSON keys.
 */
public final class VocabCraftConfig {
	public static final int TICKS_PER_SECOND = 20;

	/** Extra server-side time so network latency does not cost the player. */
	public static final int LATENCY_GRACE_TICKS = 10;

	/** Damage per failed vocab challenge: 2 HP = one heart. */
	public static final float HEART_PENALTY_DAMAGE = 2.0F;

	public static final int MIN_INTERVAL_LIMIT = 5;
	public static final int MAX_INTERVAL_LIMIT = 3600;
	public static final int MIN_TIME_LIMIT = 3;
	public static final int MAX_TIME_LIMIT = 120;
	public static final int MAX_WEIGHT = 1000;
	public static final int MIN_STREAK_REWARD_EVERY = 2;
	public static final int MAX_STREAK_REWARD_EVERY = 100;
	public static final List<String> DEFAULT_DECKS = List.of("jlpt_n5");

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Seconds between two challenges; a random value in [min, max] is picked each time. */
	public int minIntervalSeconds = 180;
	public int maxIntervalSeconds = 480;

	/** Delay before the first challenge after joining. */
	public int joinGraceSeconds = 60;

	/** Retry delay when a challenge is skipped (dead, creative, spectator). */
	public int retrySeconds = 30;

	/** Seconds the player has to answer. */
	public int timeLimitSeconds = 15;

	/** /vocabcraft pause: no challenge starts on its own until /vocabcraft resume. Kept across restarts. */
	public boolean paused = false;

	/** Language the players speak: prompts are in it, and translations into it are accepted ("en", "fr", "es", "de", "ja"). */
	public String knownLanguage = Languages.ENGLISH_CODE;

	/** Language the players learn. Only words that exist in both languages are asked. */
	public String targetLanguage = Languages.JAPANESE_CODE;

	/** Show the kana reading next to kanji, e.g. "食べる (たべる)" instead of "食べる". */
	public boolean showKanaHint = false;

	/** Play quiz sounds: a bell at the start, a countdown, then a reward or failure sound. */
	public boolean playSounds = true;

	/** Leitner spaced repetition: missed words come back more often. Off = every word equally likely. */
	public boolean spacedRepetition = true;

	/** With spaced repetition: chance (0–100) that a challenge reviews a word already seen instead of a new one. */
	public int reviewPercent = 40;

	/**
	 * With spaced repetition: no new word while a player is still learning this many words (box 1 or 2); they
	 * review those first. New words come from the easiest enabled deck first, most common words first.
	 */
	public int newWordLimit = 15;

	/** Hints: AUTO at half time (or with "?"), ASK only with "?", OFF. */
	public HintMode hints = HintMode.AUTO;

	/** Reward streaks of right answers with regeneration (and golden hearts for long streaks). */
	public boolean streakRewards = true;

	/** A reward every this many right answers in a row. */
	public int streakRewardEvery = 5;

	/** Relative chance of an item, vocab or mob challenge. */
	public int itemChallengeWeight = 50;
	public int vocabChallengeWeight = 50;
	/** Mob challenges only happen when a named mob is in sight; otherwise another type is asked. */
	public int mobChallengeWeight = 25;

	/** How much of the item is lost on a failed item challenge. */
	public ItemPenaltyMode itemPenaltyMode = ItemPenaltyMode.STACK;

	/** Which items can be asked about: CURATED (~40 easy names) or ALL (every item, game names). */
	public ItemNames itemNames = ItemNames.ALL;

	/**
	 * Decks vocab challenges are drawn from: bundled "jlpt_n5".."jlpt_n1" (Japanese–English), "words_1".."words_5"
	 * (all languages, from Wiktionary) or custom deck ids.
	 */
	public List<String> enabledDecks = new ArrayList<>(DEFAULT_DECKS);

	private transient Path path;

	public static VocabCraftConfig load(Path path) {
		VocabCraftConfig config = null;
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				config = GSON.fromJson(reader, VocabCraftConfig.class);
			} catch (IOException | JsonParseException e) {
				VocabCraftMod.LOGGER.error("Could not read {}, using defaults", path, e);
			}
		}
		if (config == null) {
			config = new VocabCraftConfig();
		}
		config.path = path;
		config.sanitize();
		config.save();
		return config;
	}

	/**
	 * Re-reads the file into this object, so everything holding it sees the new values.
	 * If the file is broken, the current settings are kept and the file is left as it is.
	 *
	 * @return the error, if the file could not be read
	 */
	public Optional<String> reload() {
		if (path == null) {
			return Optional.empty();
		}
		VocabCraftConfig fresh = null;
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				fresh = GSON.fromJson(reader, VocabCraftConfig.class);
			} catch (IOException | JsonParseException e) {
				VocabCraftMod.LOGGER.error("Could not read {}, keeping the current settings", path, e);
				return Optional.of(e.getMessage() != null ? e.getMessage() : e.toString());
			}
		}
		if (fresh == null) {
			fresh = new VocabCraftConfig(); // missing or empty file: back to defaults
		}
		fresh.sanitize();
		copyFrom(fresh);
		save();
		return Optional.empty();
	}

	/** Copies every setting (public, non-static, non-transient field) from {@code other}. */
	private void copyFrom(VocabCraftConfig other) {
		for (Field field : VocabCraftConfig.class.getDeclaredFields()) {
			int modifiers = field.getModifiers();
			if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)) {
				continue;
			}
			try {
				field.set(this, field.get(other));
			} catch (IllegalAccessException e) {
				throw new IllegalStateException("Config field must be public: " + field.getName(), e);
			}
		}
	}

	public void save() {
		if (path == null) {
			return;
		}
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			VocabCraftMod.LOGGER.error("Could not save {}", path, e);
		}
	}

	/** Clamps values edited by hand in the JSON file to the allowed ranges. */
	private void sanitize() {
		minIntervalSeconds = clamp(minIntervalSeconds, MIN_INTERVAL_LIMIT, MAX_INTERVAL_LIMIT);
		maxIntervalSeconds = clamp(maxIntervalSeconds, minIntervalSeconds, MAX_INTERVAL_LIMIT);
		joinGraceSeconds = clamp(joinGraceSeconds, 0, MAX_INTERVAL_LIMIT);
		retrySeconds = clamp(retrySeconds, MIN_INTERVAL_LIMIT, MAX_INTERVAL_LIMIT);
		timeLimitSeconds = clamp(timeLimitSeconds, MIN_TIME_LIMIT, MAX_TIME_LIMIT);
		reviewPercent = clamp(reviewPercent, 0, 100);
		newWordLimit = clamp(newWordLimit, 1, 500);
		streakRewardEvery = clamp(streakRewardEvery, MIN_STREAK_REWARD_EVERY, MAX_STREAK_REWARD_EVERY);
		itemChallengeWeight = clamp(itemChallengeWeight, 0, MAX_WEIGHT);
		vocabChallengeWeight = clamp(vocabChallengeWeight, 0, MAX_WEIGHT);
		mobChallengeWeight = clamp(mobChallengeWeight, 0, MAX_WEIGHT);
		if (itemChallengeWeight + vocabChallengeWeight + mobChallengeWeight == 0) {
			vocabChallengeWeight = 1;
		}
		if (hints == null) {
			hints = HintMode.AUTO;
		}
		if (!Languages.isSupported(knownLanguage) || !Languages.isSupported(targetLanguage)
				|| knownLanguage.equals(targetLanguage)) {
			knownLanguage = LanguagePair.DEFAULT.known().code();
			targetLanguage = LanguagePair.DEFAULT.target().code();
		}
		if (itemPenaltyMode == null) {
			itemPenaltyMode = ItemPenaltyMode.STACK;
		}
		if (itemNames == null) {
			itemNames = ItemNames.ALL;
		}
		if (enabledDecks == null || enabledDecks.isEmpty()) {
			enabledDecks = new ArrayList<>(DEFAULT_DECKS);
		}
	}

	/** The language pair players learn with. */
	public LanguagePair languagePair() {
		return LanguagePair.of(knownLanguage, targetLanguage);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
