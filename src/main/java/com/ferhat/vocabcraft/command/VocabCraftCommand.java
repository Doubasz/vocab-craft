package com.ferhat.vocabcraft.command;

import com.ferhat.vocabcraft.language.Language;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.language.Languages;
import com.ferhat.vocabcraft.VocabCraftMod;
import com.ferhat.vocabcraft.challenge.ChallengeManager;
import com.ferhat.vocabcraft.challenge.ChallengeType;
import com.ferhat.vocabcraft.challenge.HintMode;
import com.ferhat.vocabcraft.challenge.MobChallengeFactory;
import com.ferhat.vocabcraft.config.VocabCraftConfig;
import com.ferhat.vocabcraft.penalty.ItemPenaltyMode;
import com.ferhat.vocabcraft.stats.PlayerStats;
import com.ferhat.vocabcraft.text.Messages;
import com.ferhat.vocabcraft.vocab.AnkiImporter;
import com.ferhat.vocabcraft.vocab.Deck;
import com.ferhat.vocabcraft.vocab.ItemNames;
import com.ferhat.vocabcraft.vocab.VocabData;
import com.ferhat.vocabcraft.vocab.VocabRepository;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.commands.CommandPermissionLevels;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static com.ferhat.vocabcraft.config.VocabCraftConfig.MAX_INTERVAL_LIMIT;
import static com.ferhat.vocabcraft.config.VocabCraftConfig.MAX_TIME_LIMIT;
import static com.ferhat.vocabcraft.config.VocabCraftConfig.MAX_WEIGHT;
import static com.ferhat.vocabcraft.config.VocabCraftConfig.MIN_INTERVAL_LIMIT;
import static com.ferhat.vocabcraft.config.VocabCraftConfig.MIN_TIME_LIMIT;

/**
 * <pre>
 * /vocabcraft stats [player]              your results (another player's: operators only)
 * /vocabcraft trigger                      start a challenge now (type picked by weight)
 * /vocabcraft language                     (everyone) show your languages
 * /vocabcraft language &lt;known&gt; &lt;target&gt;   (everyone) your own language and the one you learn
 * /vocabcraft language reset               (everyone) back to the server's languages
 * /vocabcraft item                         start an item challenge now
 * /vocabcraft vocab                        start a vocab challenge now
 * /vocabcraft mob                          start a mob challenge now (a named mob must be in sight)
 * /vocabcraft pause (or stop)             stop all challenges until resume; running ones end with no penalty
 * /vocabcraft resume                       challenges start again, after a normal interval
 * /vocabcraft skip [players]               end the current challenge with no penalty, show the answer
 * /vocabcraft reload                       re-read config.json, the decks and the item names
 * /vocabcraft import &lt;file&gt; [columns]       Anki export in config/vocabcraft/import/ → a deck
 * /vocabcraft config                       show current settings
 * /vocabcraft config interval &lt;s&gt;          fixed interval between challenges
 * /vocabcraft config interval &lt;min&gt; &lt;max&gt; random interval in [min, max]
 * /vocabcraft config language &lt;known&gt; &lt;target&gt;  default languages for players who haven't chosen (en fr es de ja)
 * /vocabcraft config timeLimit &lt;s&gt;         seconds to answer
 * /vocabcraft config showKana &lt;true|false&gt; show kana next to kanji
 * /vocabcraft config sounds &lt;true|false&gt;   quiz sounds on or off
 * /vocabcraft config spacedRepetition &lt;true|false&gt;  missed words come back more often
 * /vocabcraft config reviewPercent &lt;0-100&gt;  share of challenges that review seen words
 * /vocabcraft config newWordLimit &lt;n&gt;     no new word while a player is learning n words
 * /vocabcraft config hints auto|ask|off    hint at half time / only with "?" in chat / never
 * /vocabcraft config streakRewards &lt;true|false&gt;  regeneration for streaks of right answers
 * /vocabcraft config streakRewards every &lt;n&gt;     a reward every n right answers in a row
 * /vocabcraft config weights &lt;item&gt; &lt;vocab&gt; [mob] relative chance of item / vocab / mob challenges
 * /vocabcraft config itemPenalty one|stack|all  how much of the item is lost
 * /vocabcraft config itemNames all|curated  every item, or ~40 easy ones
 * /vocabcraft config levels n5 n4         JLPT levels to be quizzed on
 * /vocabcraft config decks &lt;id&gt; ...       decks to be quizzed on (bundled or custom)
 * /vocabcraft decks                        list available decks
 * </pre>
 * Every command except stats needs operator rights.
 * Changes are saved to config/vocabcraft/config.json immediately.
 */
public final class VocabCraftCommand {
	/** Operator commands: gamemaster level (2), like /give. */
	private static final PermissionCheck OP = CommandPermissionLevels.LEVEL_GAMEMASTERS;

	private VocabCraftCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
								ChallengeManager manager, VocabCraftConfig config, VocabData data) {
		dispatcher.register(Commands.literal("vocabcraft")
				// Everyone can see their own stats; everything else is for operators.
				.then(Commands.literal("stats")
						.executes(ctx -> stats(ctx, manager, config, ctx.getSource().getPlayerOrException()))
						.then(Commands.argument("player", EntityArgument.player())
								.requires(Commands.hasPermission(OP))
								.executes(ctx -> stats(ctx, manager, config, EntityArgument.getPlayer(ctx, "player")))))
				// Everyone picks their own languages
				.then(languageChoice(Commands.literal("language")
								.executes(ctx -> showPlayerLanguage(ctx, manager, config, data))
								.then(Commands.literal("reset").executes(ctx -> setPlayerLanguage(ctx, manager, config, data, null))),
						(ctx, pair) -> setPlayerLanguage(ctx, manager, config, data, pair)))
				.then(op("trigger").executes(ctx -> trigger(ctx, manager, null)))
				.then(op("item").executes(ctx -> trigger(ctx, manager, ChallengeType.ITEM)))
				.then(op("vocab").executes(ctx -> trigger(ctx, manager, ChallengeType.VOCAB)))
				.then(op("mob").executes(ctx -> trigger(ctx, manager, ChallengeType.MOB)))
				.then(op("pause").executes(ctx -> pause(ctx, manager, config)))
				.then(op("stop").executes(ctx -> pause(ctx, manager, config)))
				.then(op("resume").executes(ctx -> resume(ctx, manager, config)))
				.then(op("skip")
						.executes(ctx -> skip(ctx, manager, List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("players", EntityArgument.players())
								.executes(ctx -> skip(ctx, manager, EntityArgument.getPlayers(ctx, "players")))))
				.then(op("reload").executes(ctx -> reload(ctx, manager, config, data)))
				.then(op("import")
						.then(Commands.argument("file", StringArgument.string())
								// 26.4 only accepts Minecraft's suggestion types; this one runs on the server
								.suggests(((ServerOnlyCustomSuggestion) (server, ctx, builder) -> {
									// Quoted when needed, so names with spaces work
									for (String name : data.importableFiles()) {
										builder.suggest(name.matches("[A-Za-z0-9_.+-]+") ? name : "\"" + name + "\"");
									}
									return builder.buildFuture();
								}).toBrigadier())
								.executes(ctx -> importAnki(ctx, config, data,
										StringArgument.getString(ctx, "file"), null))
								.then(Commands.argument("columns", StringArgument.greedyString())
										.executes(ctx -> importAnki(ctx, config, data,
												StringArgument.getString(ctx, "file"),
												StringArgument.getString(ctx, "columns"))))))
				.then(op("decks").executes(ctx -> listDecks(ctx, config, data.vocab())))
				.then(op("config")
						.executes(ctx -> show(ctx, config))
						.then(Commands.literal("interval")
								.then(Commands.argument("seconds", IntegerArgument.integer(MIN_INTERVAL_LIMIT, MAX_INTERVAL_LIMIT))
										.executes(ctx -> {
											int seconds = IntegerArgument.getInteger(ctx, "seconds");
											return setInterval(ctx, manager, config, seconds, seconds);
										})
										.then(Commands.argument("max", IntegerArgument.integer(MIN_INTERVAL_LIMIT, MAX_INTERVAL_LIMIT))
												.executes(ctx -> setInterval(ctx, manager, config,
														IntegerArgument.getInteger(ctx, "seconds"),
														IntegerArgument.getInteger(ctx, "max"))))))
						.then(languageChoice(Commands.literal("language"), (ctx, pair) -> setLanguage(ctx, config, data, pair)))
						.then(Commands.literal("timeLimit")
								.then(Commands.argument("seconds", IntegerArgument.integer(MIN_TIME_LIMIT, MAX_TIME_LIMIT))
										.executes(ctx -> {
											config.timeLimitSeconds = IntegerArgument.getInteger(ctx, "seconds");
											return saved(ctx, config, "Time limit set to " + config.timeLimitSeconds + "s");
										})))
						.then(Commands.literal("showKana")
								.then(Commands.argument("enabled", BooleanArgument.bool())
										.executes(ctx -> {
											config.showKanaHint = BooleanArgument.getBool(ctx, "enabled");
											return saved(ctx, config, "Kana hint " + (config.showKanaHint ? "on" : "off"));
										})))
						.then(Commands.literal("sounds")
								.then(Commands.argument("enabled", BooleanArgument.bool())
										.executes(ctx -> {
											config.playSounds = BooleanArgument.getBool(ctx, "enabled");
											return saved(ctx, config, "Sounds " + (config.playSounds ? "on" : "off"));
										})))
						.then(Commands.literal("spacedRepetition")
								.then(Commands.argument("enabled", BooleanArgument.bool())
										.executes(ctx -> {
											config.spacedRepetition = BooleanArgument.getBool(ctx, "enabled");
											return saved(ctx, config, "Spaced repetition " + (config.spacedRepetition ? "on" : "off"));
										})))
						.then(Commands.literal("reviewPercent")
								.then(Commands.argument("percent", IntegerArgument.integer(0, 100))
										.executes(ctx -> {
											config.reviewPercent = IntegerArgument.getInteger(ctx, "percent");
											return saved(ctx, config, config.reviewPercent + "% of challenges review words you've seen");
										})))
						.then(Commands.literal("newWordLimit")
								.then(Commands.argument("words", IntegerArgument.integer(1, 500))
										.executes(ctx -> {
											config.newWordLimit = IntegerArgument.getInteger(ctx, "words");
											return saved(ctx, config, "No new word while a player is learning "
													+ config.newWordLimit + " words; they review those first");
										})))
						.then(Commands.literal("hints")
								.then(hints("auto", HintMode.AUTO, config))
								.then(hints("ask", HintMode.ASK, config))
								.then(hints("off", HintMode.OFF, config)))
						.then(Commands.literal("streakRewards")
								.then(Commands.argument("enabled", BooleanArgument.bool())
										.executes(ctx -> {
											config.streakRewards = BooleanArgument.getBool(ctx, "enabled");
											return saved(ctx, config, "Streak rewards " + (config.streakRewards ? "on" : "off"));
										}))
								.then(Commands.literal("every")
										.then(Commands.argument("answers", IntegerArgument.integer(
														VocabCraftConfig.MIN_STREAK_REWARD_EVERY, VocabCraftConfig.MAX_STREAK_REWARD_EVERY))
												.executes(ctx -> {
													config.streakRewardEvery = IntegerArgument.getInteger(ctx, "answers");
													return saved(ctx, config, "A streak reward every "
															+ config.streakRewardEvery + " right answers in a row");
												}))))
						.then(Commands.literal("weights")
								.then(Commands.argument("item", IntegerArgument.integer(0, MAX_WEIGHT))
										.then(Commands.argument("vocab", IntegerArgument.integer(0, MAX_WEIGHT))
												.executes(ctx -> setWeights(ctx, config,
														IntegerArgument.getInteger(ctx, "item"),
														IntegerArgument.getInteger(ctx, "vocab"), config.mobChallengeWeight))
												.then(Commands.argument("mob", IntegerArgument.integer(0, MAX_WEIGHT))
														.executes(ctx -> setWeights(ctx, config,
																IntegerArgument.getInteger(ctx, "item"),
																IntegerArgument.getInteger(ctx, "vocab"),
																IntegerArgument.getInteger(ctx, "mob")))))))
						.then(Commands.literal("itemPenalty")
								.then(itemPenalty("one", ItemPenaltyMode.ONE, config))
								.then(itemPenalty("stack", ItemPenaltyMode.STACK, config))
								.then(itemPenalty("all", ItemPenaltyMode.ALL_OF_TYPE, config)))
						.then(Commands.literal("itemNames")
								.then(itemNames("all", ItemNames.ALL, config, data))
								.then(itemNames("curated", ItemNames.CURATED, config, null)))
						.then(Commands.literal("levels")
								.then(Commands.argument("levels", StringArgument.greedyString())
										.executes(ctx -> setLevels(ctx, config, data.vocab(), StringArgument.getString(ctx, "levels")))))
						.then(Commands.literal("decks")
								.then(Commands.argument("decks", StringArgument.greedyString())
										.executes(ctx -> setDecks(ctx, config, data.vocab(), StringArgument.getString(ctx, "decks")))))));
	}

	/** A subcommand only operators can use. */
	private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
		return Commands.literal(name).requires(Commands.hasPermission(OP));
	}

	/** {@code /vocabcraft stats [player]}, in the language of whoever asks (English from the console). */
	private static int stats(CommandContext<CommandSourceStack> ctx, ChallengeManager manager, VocabCraftConfig config,
							 ServerPlayer player) {
		PlayerStats stats = manager.stats().get(player.getUUID());
		ServerPlayer viewer = ctx.getSource().getPlayer();
		String ui = viewer == null ? Languages.ENGLISH_CODE
				: manager.stats().get(viewer.getUUID()).languagePair(config.languagePair()).known().code();
		MutableComponent message = Component.literal(Messages.get(ui, "vocabcraft.stats.title", player.getName().getString()))
				.withStyle(ChatFormatting.AQUA);
		if (stats.answered() == 0 && stats.skipped == 0) {
			message.append(Component.literal("\n  " + Messages.get(ui, "vocabcraft.stats.none")).withStyle(ChatFormatting.GRAY));
			ctx.getSource().sendSuccess(() -> message, false);
			return 1;
		}
		message.append(line(ui, "answered", stats.answered(), stats.correct, stats.accuracyPercent()));
		message.append(line(ui, "wrong", stats.wrong, stats.timeouts, stats.skipped, stats.hintsUsed));
		message.append(line(ui, "streak", stats.streak, stats.bestStreak));
		message.append(line(ui, "lost", stats.heartsLost, stats.itemsLost));
		int[] boxes = stats.boxCounts();
		int seen = Arrays.stream(boxes).sum();
		message.append(line(ui, "words", seen, boxes[0], boxes[1] + boxes[2] + boxes[3], boxes[4]));
		List<PlayerStats.Missed> missed = stats.mostMissed(5);
		if (!missed.isEmpty()) {
			message.append(Component.literal("\n  " + Messages.get(ui, "vocabcraft.stats.most_missed")).withStyle(ChatFormatting.YELLOW));
			for (PlayerStats.Missed word : missed) {
				message.append(Component.literal("\n    " + word.label()).withStyle(ChatFormatting.WHITE))
						.append(Component.literal("  " + Messages.get(ui, "vocabcraft.stats.missed", word.wrong(), word.asked()))
								.withStyle(ChatFormatting.RED));
			}
		}
		ctx.getSource().sendSuccess(() -> message, false);
		return 1;
	}

	/** "  Answered: 12  (10 correct, 83%)": label {@code vocabcraft.stats.<name>}, value {@code <name>_value}. */
	private static MutableComponent line(String ui, String name, Object... values) {
		return Component.literal("\n  " + Messages.get(ui, "vocabcraft.stats.label", Messages.get(ui, "vocabcraft.stats." + name)) + " ")
				.withStyle(ChatFormatting.GRAY)
				.append(Component.literal(Messages.get(ui, "vocabcraft.stats." + name + "_value", values))
						.withStyle(ChatFormatting.WHITE));
	}

	/** "n5 n4", "N5,N4" or "5 4" → [jlpt_n5, jlpt_n4]. */
	private static int setLevels(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabRepository vocab,
								 String input) {
		Set<String> ids = new LinkedHashSet<>();
		for (String token : input.toLowerCase(Locale.ROOT).strip().split("[\\s,]+")) {
			String level = token.replaceFirst("^(jlpt_)?n?", "");
			if (!level.matches("[1-5]")) {
				ctx.getSource().sendFailure(Component.literal("Unknown level '" + token + "'. Use n5, n4, n3, n2 or n1."));
				return 0;
			}
			ids.add("jlpt_n" + level);
		}
		return applyDecks(ctx, config, vocab, ids);
	}

	private static int setDecks(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabRepository vocab,
								String input) {
		Set<String> ids = new LinkedHashSet<>(List.of(input.strip().split("[\\s,]+")));
		for (String id : ids) {
			if (vocab.deck(id).isEmpty()) {
				ctx.getSource().sendFailure(Component.literal("Unknown deck '" + id + "'. See /vocabcraft decks."));
				return 0;
			}
		}
		return applyDecks(ctx, config, vocab, ids);
	}

	private static int applyDecks(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabRepository vocab,
								  Set<String> ids) {
		config.enabledDecks = new ArrayList<>(ids);
		int words = ids.stream().mapToInt(id -> vocab.deck(id).map(deck -> deck.words().size()).orElse(0)).sum();
		return saved(ctx, config, "Decks set to " + String.join(", ", ids) + " (" + words + " words)");
	}

	private static int listDecks(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabRepository vocab) {
		MutableComponent message = Component.literal("Available decks:").withStyle(ChatFormatting.AQUA);
		for (Deck deck : vocab.decks()) {
			boolean enabled = config.enabledDecks.contains(deck.id());
			message.append(Component.literal("\n  " + (enabled ? "✓ " : "   ") + deck.id() + " — " + deck.title()
					+ " (" + deck.words().size() + " words, " + String.join(" ", VocabRepository.languages(deck)) + ")")
					.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		}
		ctx.getSource().sendSuccess(() -> message, false);
		return 1;
	}

	/** What to do with a chosen language pair. */
	@FunctionalInterface
	private interface LanguageSetter {
		int set(CommandContext<CommandSourceStack> ctx, LanguagePair pair) throws CommandSyntaxException;
	}

	/** Adds {@code <known> <target>} to {@code root}: one literal per language code, so no custom suggestion is needed. */
	private static LiteralArgumentBuilder<CommandSourceStack> languageChoice(LiteralArgumentBuilder<CommandSourceStack> root,
																			  LanguageSetter setter) {
		for (Language known : Languages.all()) {
			LiteralArgumentBuilder<CommandSourceStack> knownNode = Commands.literal(known.code());
			for (Language target : Languages.all()) {
				if (target != known) {
					knownNode.then(Commands.literal(target.code())
							.executes(ctx -> setter.set(ctx, new LanguagePair(known, target))));
				}
			}
			root.then(knownNode);
		}
		return root;
	}

	/** {@code /vocabcraft language}: the player's languages and where they come from, in the language they speak. */
	private static int showPlayerLanguage(CommandContext<CommandSourceStack> ctx, ChallengeManager manager,
										  VocabCraftConfig config, VocabData data) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		PlayerStats stats = manager.stats().get(player.getUUID());
		LanguagePair pair = stats.languagePair(config.languagePair());
		String ui = pair.known().code();
		boolean own = stats.languagePair(null) != null;
		String origin = Messages.get(ui, own ? "vocabcraft.lang_cmd.own" : "vocabcraft.lang_cmd.default");
		String codes = String.join(" ", Languages.JAPANESE_CODE, Languages.ENGLISH_CODE, Languages.FRENCH_CODE,
				Languages.SPANISH_CODE, Languages.GERMAN_CODE);
		MutableComponent message = Component.literal(Messages.get(ui, "vocabcraft.lang_cmd.status", describe(ui, pair), origin,
						wordsFor(ui, data, config, pair))).withStyle(ChatFormatting.GOLD)
				.append(Component.literal("\n" + Messages.get(ui, "vocabcraft.lang_cmd.change", codes)).withStyle(ChatFormatting.GRAY));
		if (own) {
			message.append(Component.literal("\n" + Messages.get(ui, "vocabcraft.lang_cmd.reset_hint")).withStyle(ChatFormatting.GRAY));
		}
		ctx.getSource().sendSuccess(() -> message, false);
		return 1;
	}

	/**
	 * {@code /vocabcraft language <known> <target>} or {@code reset} ({@code pair} null): only for this player.
	 * The reply is already in the new language they speak.
	 */
	private static int setPlayerLanguage(CommandContext<CommandSourceStack> ctx, ChallengeManager manager,
										 VocabCraftConfig config, VocabData data, LanguagePair pair) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		PlayerStats stats = manager.stats().get(player.getUUID());
		stats.setLanguagePair(pair);
		manager.stats().save(player.getUUID());
		LanguagePair effective = stats.languagePair(config.languagePair());
		String ui = effective.known().code();
		String key = pair == null ? "vocabcraft.lang_cmd.reset" : "vocabcraft.lang_cmd.set";
		ctx.getSource().sendSuccess(() -> Component.literal(Messages.get(ui, key, describe(ui, effective),
				wordsFor(ui, data, config, effective))).withStyle(ChatFormatting.GREEN), false);
		if (data.vocab().wordCount(data.vocab().decksFor(config.enabledDecks, effective), effective) == 0) {
			ctx.getSource().sendFailure(Component.literal(Messages.get(ui, "vocabcraft.lang_cmd.no_words",
					Messages.languageName(ui, effective.known().code()), Messages.languageName(ui, effective.target().code()))));
		}
		return 1;
	}

	/** "you speak English and learn Japanese", in {@code ui}. */
	private static String describe(String ui, LanguagePair pair) {
		return Messages.get(ui, "vocabcraft.lang_cmd.pair", Messages.languageName(ui, pair.known().code()),
				Messages.languageName(ui, pair.target().code()));
	}

	/** "454 words" or "454 words from words_1" when the server's decks have none for the pair. */
	private static String wordsFor(String ui, VocabData data, VocabCraftConfig config, LanguagePair pair) {
		List<String> decks = data.vocab().decksFor(config.enabledDecks, pair);
		int words = data.vocab().wordCount(decks, pair);
		return decks.equals(config.enabledDecks) ? Messages.get(ui, "vocabcraft.lang_cmd.words", words)
				: Messages.get(ui, "vocabcraft.lang_cmd.words_from", words, String.join(", ", decks));
	}

	private static int setLanguage(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabData data,
								   LanguagePair pair) {
		config.knownLanguage = pair.known().code();
		config.targetLanguage = pair.target().code();
		int words = data.vocab().wordCount(config.enabledDecks, pair);
		String switched = "";
		if (words == 0) {
			// E.g. English → French with only JLPT decks enabled: switch to the multilingual starter deck
			List<String> starter = VocabRepository.MULTILINGUAL_DECKS;
			int starterWords = data.vocab().wordCount(starter, pair);
			if (starterWords > 0) {
				config.enabledDecks = new ArrayList<>(starter);
				words = starterWords;
				switched = ", decks " + String.join(" ", starter) + " enabled (easiest words first)";
			}
		}
		saved(ctx, config, "Language: " + describe(pair) + " (" + words + " words in the enabled decks" + switched + ")");
		if (words == 0) {
			ctx.getSource().sendFailure(Component.literal("No enabled deck has words in both " + pair.known().name()
					+ " and " + pair.target().name() + ". Enable another deck, see /vocabcraft decks."));
		}
		return 1;
	}

	/** "learning Japanese from English" */
	private static String describe(LanguagePair pair) {
		return "learning " + pair.target().name() + " from " + pair.known().name();
	}

	private static LiteralArgumentBuilder<CommandSourceStack> hints(String name, HintMode mode, VocabCraftConfig config) {
		String description = switch (mode) {
			case AUTO -> "at half time, or by typing ? in chat";
			case ASK -> "only by typing ? in chat";
			case OFF -> "off";
		};
		return Commands.literal(name).executes(ctx -> {
			config.hints = mode;
			return saved(ctx, config, "Hints: " + description);
		});
	}

	private static LiteralArgumentBuilder<CommandSourceStack> itemPenalty(String name, ItemPenaltyMode mode,
																		   VocabCraftConfig config) {
		return Commands.literal(name).executes(ctx -> {
			config.itemPenaltyMode = mode;
			return saved(ctx, config, "Item penalty set to " + name);
		});
	}

	private static LiteralArgumentBuilder<CommandSourceStack> itemNames(String name, ItemNames names,
																		 VocabCraftConfig config, VocabData data) {
		return Commands.literal(name).executes(ctx -> {
			config.itemNames = names;
			int result = saved(ctx, config, "Item names set to " + name);
			if (data != null && !data.gameItemNamesAvailable()) {
				ctx.getSource().sendSuccess(() -> Component.literal("No config/vocabcraft/items_vanilla.json found, so only "
						+ "the curated items are used. Generate it with tools/build_item_names.py (personal use only).")
						.withStyle(ChatFormatting.YELLOW), false);
			}
			return result;
		});
	}

	private static int setWeights(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, int item, int vocab,
								  int mob) {
		if (item + vocab + mob == 0) {
			ctx.getSource().sendFailure(Component.literal("At least one weight must be above 0"));
			return 0;
		}
		config.itemChallengeWeight = item;
		config.vocabChallengeWeight = vocab;
		config.mobChallengeWeight = mob;
		return saved(ctx, config, "Weights set to item " + item + " / vocab " + vocab + " / mob " + mob);
	}

	private static int skip(CommandContext<CommandSourceStack> ctx, ChallengeManager manager,
							Collection<ServerPlayer> players) {
		CommandSourceStack source = ctx.getSource();
		long now = source.getServer().getTickCount();
		int skipped = 0;
		for (ServerPlayer player : players) {
			if (manager.skip(player, now)) {
				skipped++;
			}
		}
		if (skipped == 0) {
			source.sendFailure(Component.literal(players.size() == 1 ? "No active challenge to skip."
					: "None of these players has an active challenge."));
			return 0;
		}
		// Skipping your own challenge already shows the answer in chat; tell the operator otherwise.
		ServerPlayer self = source.getPlayer();
		if (players.size() > 1 || self == null || !players.contains(self)) {
			int count = skipped;
			source.sendSuccess(() -> Component.literal("Skipped " + count + " challenge" + (count == 1 ? "" : "s"))
					.withStyle(ChatFormatting.GREEN), true);
		}
		return skipped;
	}

	private static int importAnki(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, VocabData data,
								  String file, String columns) {
		CommandSourceStack source = ctx.getSource();
		VocabData.ImportReport report;
		try {
			Optional<AnkiImporter.Columns> mapping = columns == null
					? Optional.empty() : Optional.of(AnkiImporter.parseColumns(columns));
			report = data.importAnki(file, mapping);
		} catch (IllegalArgumentException e) {
			source.sendFailure(Component.literal(e.getMessage()));
			return 0;
		} catch (IOException e) {
			VocabCraftMod.LOGGER.error("Anki import of {} failed", file, e);
			source.sendFailure(Component.literal("Could not import " + file + ": " + e.getMessage()));
			return 0;
		}
		VocabData.ImportReport r = report;
		MutableComponent message = Component.literal((r.replaced() ? "Re-imported " : "Imported ") + r.words()
				+ " words into deck " + r.deckId()).withStyle(ChatFormatting.GREEN);
		message.append(Component.literal("\n  Columns: " + r.columns().describe()
				+ (columns == null ? " (detected; give your own after the file name if they're wrong)" : ""))
				.withStyle(ChatFormatting.GRAY));
		if (r.skipped() > 0 || r.merged() > 0) {
			message.append(Component.literal("\n  " + r.skipped() + " rows skipped (no reading or meaning), "
					+ r.merged() + " duplicates merged").withStyle(ChatFormatting.GRAY));
		}
		if (config.enabledDecks.contains(r.deckId())) {
			message.append(Component.literal("\n  Already enabled.").withStyle(ChatFormatting.GRAY));
		} else {
			// Clicking puts the command in the chat box, ready to send or edit
			String enable = "/vocabcraft config decks " + String.join(" ", config.enabledDecks) + " " + r.deckId();
			message.append(Component.literal("\n  [Click to enable it]").withStyle(style -> style
					.withColor(ChatFormatting.AQUA).withUnderlined(true)
					.withClickEvent(new ClickEvent.SuggestCommand(enable))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(enable)))));
		}
		source.sendSuccess(() -> message, true);
		return r.words();
	}

	private static int reload(CommandContext<CommandSourceStack> ctx, ChallengeManager manager,
							  VocabCraftConfig config, VocabData data) {
		CommandSourceStack source = ctx.getSource();
		List<String> problems = new ArrayList<>();
		config.reload().ifPresent(error -> problems.add("config.json: " + error + " (kept the previous settings)"));
		problems.addAll(data.reload());
		VocabCraftMod.unknownDecks(config, data).forEach(id -> problems.add("unknown deck in config: " + id));
		// New intervals apply now; challenges in progress keep the word they were asked.
		manager.scheduler().rescheduleAll(source.getServer().getTickCount());

		source.sendSuccess(() -> Component.literal("Vocab Craft reloaded: " + data.vocab().decks().size() + " decks ("
				+ data.wordCount() + " words), " + data.allItems().entries().size() + " item names")
				.withStyle(ChatFormatting.GREEN), true);
		for (String problem : problems) {
			source.sendFailure(Component.literal("  " + problem));
		}
		return problems.isEmpty() ? 1 : 0;
	}

	private static int trigger(CommandContext<CommandSourceStack> ctx, ChallengeManager manager, ChallengeType type)
			throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayerOrException();
		return switch (manager.start(player, source.getServer().getTickCount(), type)) {
			case STARTED -> 1;
			case ALREADY_ACTIVE -> {
				source.sendFailure(Component.literal("You already have an active challenge."));
				yield 0;
			}
			case NO_ELIGIBLE_ITEM -> {
				source.sendFailure(Component.literal("No item in your inventory has a name in both of your languages yet."));
				yield 0;
			}
			case NO_MOB_NEARBY -> {
				source.sendFailure(Component.literal("No mob with a name in both of your languages in sight (within "
						+ (int) MobChallengeFactory.RADIUS + " blocks)."));
				yield 0;
			}
			case NO_WORDS -> {
				source.sendFailure(Component.literal("The enabled decks have no words. See /vocabcraft decks."));
				yield 0;
			}
		};
	}

	private static int setInterval(CommandContext<CommandSourceStack> ctx, ChallengeManager manager,
								   VocabCraftConfig config, int min, int max) {
		if (max < min) {
			ctx.getSource().sendFailure(Component.literal("max (" + max + ") must be >= min (" + min + ")"));
			return 0;
		}
		config.minIntervalSeconds = min;
		config.maxIntervalSeconds = max;
		// Apply right away instead of waiting for the old countdown to finish.
		manager.scheduler().rescheduleAll(ctx.getSource().getServer().getTickCount());
		String range = min == max ? min + "s" : min + "-" + max + "s";
		return saved(ctx, config, "Interval set to " + range);
	}

	private static int show(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config) {
		String interval = config.minIntervalSeconds == config.maxIntervalSeconds
				? config.minIntervalSeconds + "s"
				: config.minIntervalSeconds + "-" + config.maxIntervalSeconds + "s";
		ctx.getSource().sendSuccess(() -> Component.literal("Vocab Craft settings:").withStyle(ChatFormatting.AQUA)
				.append(config.paused ? Component.literal("\n  PAUSED: no challenges until /vocabcraft resume")
						.withStyle(ChatFormatting.GOLD) : Component.empty())
				.append(Component.literal("\n  interval: " + interval).withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  language: " + describe(config.languagePair())
						+ " (default; players can pick their own with /vocabcraft language)").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  timeLimit: " + config.timeLimitSeconds + "s").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  showKana: " + config.showKanaHint).withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  sounds: " + config.playSounds).withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  spacedRepetition: " + config.spacedRepetition
						+ " (review " + config.reviewPercent + "%, new words while learning < " + config.newWordLimit + ")")
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  hints: " + config.hints.name().toLowerCase(Locale.ROOT))
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  streakRewards: " + config.streakRewards
						+ " (every " + config.streakRewardEvery + ")").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  weights: item " + config.itemChallengeWeight
						+ " / vocab " + config.vocabChallengeWeight + " / mob " + config.mobChallengeWeight)
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  itemPenalty: " + config.itemPenaltyMode.name().toLowerCase(Locale.ROOT))
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  itemNames: " + config.itemNames.name().toLowerCase(Locale.ROOT))
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal("\n  decks: " + String.join(", ", config.enabledDecks))
						.withStyle(ChatFormatting.GRAY)), false);
		return 1;
	}

	private static int pause(CommandContext<CommandSourceStack> ctx, ChallengeManager manager, VocabCraftConfig config) {
		if (config.paused) {
			ctx.getSource().sendFailure(Component.literal("Challenges are already paused. /vocabcraft resume to restart them."));
			return 0;
		}
		MinecraftServer server = ctx.getSource().getServer();
		int ended = manager.pause(server);
		server.getPlayerList().broadcastSystemMessage(Component.literal("[Vocab Craft] Challenges paused"
				+ (ended > 0 ? " (" + ended + " running challenge" + (ended == 1 ? "" : "s") + " ended, no penalty)" : "")
				+ ".").withStyle(ChatFormatting.YELLOW), false);
		return 1;
	}

	private static int resume(CommandContext<CommandSourceStack> ctx, ChallengeManager manager, VocabCraftConfig config) {
		if (!config.paused) {
			ctx.getSource().sendFailure(Component.literal("Challenges are not paused."));
			return 0;
		}
		MinecraftServer server = ctx.getSource().getServer();
		manager.resume(server);
		String interval = config.minIntervalSeconds == config.maxIntervalSeconds ? config.minIntervalSeconds + "s"
				: config.minIntervalSeconds + "-" + config.maxIntervalSeconds + "s";
		server.getPlayerList().broadcastSystemMessage(Component.literal("[Vocab Craft] Challenges resumed. The next one in "
				+ interval + ".").withStyle(ChatFormatting.GREEN), false);
		return 1;
	}

	private static int saved(CommandContext<CommandSourceStack> ctx, VocabCraftConfig config, String message) {
		config.save();
		ctx.getSource().sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GREEN), false);
		return 1;
	}
}
