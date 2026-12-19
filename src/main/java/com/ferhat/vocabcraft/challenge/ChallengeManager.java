package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.config.VocabCraftConfig;
import com.ferhat.vocabcraft.net.ChallengeCancelPayload;
import com.ferhat.vocabcraft.net.ChallengeHintPayload;
import com.ferhat.vocabcraft.net.ChallengeResultPayload;
import com.ferhat.vocabcraft.net.ChallengeStartPayload;
import com.ferhat.vocabcraft.penalty.HeartPenalty;
import com.ferhat.vocabcraft.penalty.ItemPenalty;
import com.ferhat.vocabcraft.penalty.Penalty;
import com.ferhat.vocabcraft.penalty.PenaltyResult;
import com.ferhat.vocabcraft.reward.StreakReward;
import com.ferhat.vocabcraft.reward.StreakRewards;
import com.ferhat.vocabcraft.stats.PlayerStats;
import com.ferhat.vocabcraft.text.Messages;
import com.ferhat.vocabcraft.stats.PlayerStatsStore;
import com.ferhat.vocabcraft.stats.SpacedRepetition;
import com.ferhat.vocabcraft.vocab.DeckWord;
import com.ferhat.vocabcraft.vocab.VocabData;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import com.ferhat.vocabcraft.vocab.VocabRepository;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.ferhat.vocabcraft.language.LanguagePair;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns every player's active challenge: starts it, checks the answer, applies the penalty on failure or timeout.
 * The server is the only authority; the client only displays and sends text.
 */
public final class ChallengeManager {
	public enum StartResult { STARTED, ALREADY_ACTIVE, NO_ELIGIBLE_ITEM, NO_MOB_NEARBY, NO_WORDS }

	private final VocabCraftConfig config;
	private final ChallengeScheduler scheduler;
	private final ItemChallengeFactory itemFactory;
	private final MobChallengeFactory mobFactory;
	private final VocabData data;
	private final PlayerStatsStore stats;
	private final Penalty heartPenalty;
	private final Penalty itemPenalty;
	private final Map<UUID, Challenge> active = new ConcurrentHashMap<>();
	/** Players whose current challenge already showed a hint. */
	private final Set<UUID> hinted = ConcurrentHashMap.newKeySet();

	public ChallengeManager(VocabCraftConfig config, ChallengeScheduler scheduler, ItemChallengeFactory itemFactory,
							MobChallengeFactory mobFactory, VocabData data, PlayerStatsStore stats) {
		this.config = config;
		this.scheduler = scheduler;
		this.itemFactory = itemFactory;
		this.mobFactory = mobFactory;
		this.data = data;
		this.stats = stats;
		this.heartPenalty = new HeartPenalty();
		this.itemPenalty = new ItemPenalty(config, heartPenalty);
	}

	public ChallengeScheduler scheduler() {
		return scheduler;
	}

	public void onJoin(ServerPlayer player, long now) {
		scheduler.scheduleAfterJoin(player.getUUID(), now);
	}

	public void onDisconnect(ServerPlayer player) {
		active.remove(player.getUUID());
		scheduler.remove(player.getUUID());
		stats.unload(player.getUUID());
	}

	public PlayerStatsStore stats() {
		return stats;
	}

	/** Called at the end of every server tick. */
	public void tick(MinecraftServer server) {
		long now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			Challenge challenge = active.get(id);

			if (challenge != null) {
				if (player.isDeadOrDying()) {
					// Died during the challenge: cancel without penalty.
					cancel(player, "died", now);
				} else if (now > challenge.deadlineTick()) {
					fail(player, challenge, "", true, now);
				} else {
					if (config.playSounds && isCountdownTick(challenge, now)) {
						QuizSounds.countdown(player);
					}
					if (config.hints == HintMode.AUTO && !hinted.contains(id) && isHalfTime(challenge, now)) {
						showHint(player, challenge);
					}
				}
			} else if (!config.paused && scheduler.isDue(id, now)) {
				if (canReceiveChallenge(player)) {
					start(player, now, null);
				} else {
					scheduler.scheduleRetry(id, now);
				}
			}
		}
	}

	/**
	 * Starts a challenge right away (used by the scheduler and the /vocabcraft commands).
	 *
	 * @param forcedType type to start, or {@code null} to pick by weight.
	 *                   A weighted pick falls back to another type when it has nothing to ask (no named item in
	 *                   the inventory, no named mob in sight, no words in the enabled decks); a forced type does not.
	 */
	public StartResult start(ServerPlayer player, long now, ChallengeType forcedType) {
		if (active.containsKey(player.getUUID())) {
			return StartResult.ALREADY_ACTIVE;
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		ChallengeType type = forcedType != null ? forcedType : randomType(random);
		Direction direction = Direction.values()[random.nextInt(Direction.values().length)];

		int timeLimit = config.timeLimitSeconds;
		long deadline = now
				+ (long) timeLimit * VocabCraftConfig.TICKS_PER_SECOND
				+ VocabCraftConfig.LATENCY_GRACE_TICKS;

		PlayerStats playerStats = stats.get(player.getUUID());
		LanguagePair pair = playerStats.languagePair(config.languagePair());
		Optional<Built> built = build(type, player, playerStats, pair, direction, deadline, random);
		if (built.isEmpty()) {
			if (forcedType != null) {
				return switch (forcedType) {
					case ITEM -> StartResult.NO_ELIGIBLE_ITEM;
					case MOB -> StartResult.NO_MOB_NEARBY;
					case VOCAB -> StartResult.NO_WORDS;
				};
			}
			// Nothing to ask for the type picked: try the others, vocab first
			for (ChallengeType other : List.of(ChallengeType.VOCAB, ChallengeType.ITEM, ChallengeType.MOB)) {
				if (other != type && built.isEmpty()) {
					built = build(other, player, playerStats, pair, direction, deadline, random);
				}
			}
			if (built.isEmpty()) {
				return StartResult.NO_WORDS;
			}
		}
		Challenge challenge = built.get().challenge();
		ItemStack icon = built.get().icon();
		active.put(player.getUUID(), challenge);
		hinted.remove(player.getUUID());
		if (built.get().mob() != null) {
			MobChallengeFactory.highlight(built.get().mob(),
					timeLimit * VocabCraftConfig.TICKS_PER_SECOND + VocabCraftConfig.LATENCY_GRACE_TICKS);
		}
		if (config.playSounds) {
			QuizSounds.start(player);
		}

		if (ServerPlayNetworking.canSend(player, ChallengeStartPayload.TYPE)) {
			ServerPlayNetworking.send(player, new ChallengeStartPayload(ui(challenge), challenge.answerLanguage().code(),
					direction == Direction.FROM_TARGET, challenge.prompt(),
					timeLimit * VocabCraftConfig.TICKS_PER_SECOND, icon));
			return StartResult.STARTED;
		}
		// Client without the mod: fall back to a chat prompt.
		String ui = ui(challenge);
		MutableComponent message = prefix()
				.append(Component.literal(Messages.sayIt(ui, challenge.answerLanguage().code()) + ": ")
						.withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(challenge.prompt()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
		if (challenge.type() == ChallengeType.ITEM) {
			message.append(Component.literal(" " + Messages.get(ui, "vocabcraft.chat.at_stake") + " ")
					.withStyle(ChatFormatting.RED)).append(icon.getHoverName());
		} else if (challenge.type() == ChallengeType.MOB) {
			message.append(Component.literal(" " + Messages.get(ui, "vocabcraft.chat.glowing_mob"))
					.withStyle(ChatFormatting.AQUA));
		}
		player.sendSystemMessage(message.append(Component.literal(" " + Messages.get(ui, "vocabcraft.chat.time_limit", timeLimit))
				.withStyle(ChatFormatting.GRAY)));
		return StartResult.STARTED;
	}

	/**
	 * Handles a chat message from a player.
	 *
	 * @return true if the message was an answer and must be hidden from chat
	 */
	public boolean onAnswer(ServerPlayer player, String text, long now) {
		Challenge challenge = active.get(player.getUUID());
		if (challenge == null) {
			return false;
		}
		if (now > challenge.deadlineTick()) {
			// Too late: tick() resolves it as a timeout. Still hide the message.
			return true;
		}
		if (HINT_REQUESTS.contains(text.strip().toLowerCase(Locale.ROOT))) {
			if (config.hints == HintMode.OFF) {
				player.sendSystemMessage(prefix().append(Component.literal(Messages.get(ui(challenge), "vocabcraft.chat.hints_off"))
						.withStyle(ChatFormatting.GRAY)));
			} else {
				showHint(player, challenge);
			}
			return true;
		}
		if (challenge.isCorrect(text)) {
			succeed(player, challenge, text, now);
		} else {
			fail(player, challenge, text, false, now);
		}
		return true;
	}

	/** Chat messages that ask for a hint instead of answering. */
	private static final Set<String> HINT_REQUESTS = Set.of("?", "？", "hint");

	/** Shows the hint on the panel (or in chat for players without the mod). Counted once per challenge. */
	private void showHint(ServerPlayer player, Challenge challenge) {
		if (hinted.add(player.getUUID())) {
			stats.get(player.getUUID()).recordHint();
			stats.save(player.getUUID());
		}
		String hint = challenge.hint();
		if (ServerPlayNetworking.canSend(player, ChallengeHintPayload.TYPE)) {
			ServerPlayNetworking.send(player, new ChallengeHintPayload(hint));
		} else {
			player.sendSystemMessage(prefix()
					.append(Component.literal(Messages.get(ui(challenge), "vocabcraft.chat.hint") + " ").withStyle(ChatFormatting.YELLOW))
					.append(Component.literal(hint).withStyle(ChatFormatting.WHITE)));
		}
	}

	/** True once half the answer time has passed (as shown to the player, without the latency grace). */
	private boolean isHalfTime(Challenge challenge, long now) {
		long left = challenge.deadlineTick() - VocabCraftConfig.LATENCY_GRACE_TICKS - now;
		return left <= (long) config.timeLimitSeconds * VocabCraftConfig.TICKS_PER_SECOND / 2;
	}

	/** True if the player has a challenge waiting for an answer. */
	public boolean hasActive(ServerPlayer player) {
		return active.containsKey(player.getUUID());
	}

	/**
	 * /vocabcraft pause: stops challenges for everyone until {@link #resume}. Running challenges end with no
	 * penalty (not counted as skipped), and none start on their own. Saved in the config.
	 *
	 * @return how many running challenges were ended
	 */
	public int pause(MinecraftServer server) {
		config.paused = true;
		config.save();
		long now = server.getTickCount();
		int ended = 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (cancel(player, "paused", now)) {
				ended++;
			}
		}
		return ended;
	}

	/** /vocabcraft resume: challenges start again, the first one after a normal interval (not right away). */
	public void resume(MinecraftServer server) {
		config.paused = false;
		config.save();
		long now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			scheduler.scheduleNext(player.getUUID(), now);
		}
	}

	/**
	 * /vocabcraft skip: ends the player's challenge with no penalty and shows the answer. Counted in the stats
	 * as skipped; the streak is kept.
	 *
	 * @return false if the player had no active challenge
	 */
	public boolean skip(ServerPlayer player, long now) {
		Challenge challenge = active.get(player.getUUID());
		if (challenge == null || !cancel(player, "skipped", now)) {
			return false;
		}
		stats.get(player.getUUID()).recordSkip(challenge.wordKey());
		stats.save(player.getUUID());
		return true;
	}

	/**
	 * Ends the player's challenge with no penalty and shows the answer.
	 *
	 * @param reason why, a key under vocabcraft.reason in the lang files: "skipped", "paused"
	 * @return false if the player had no active challenge
	 */
	private boolean cancel(ServerPlayer player, String reason, long now) {
		Challenge challenge = active.remove(player.getUUID());
		if (challenge == null) {
			return false;
		}
		String label = Messages.get(ui(challenge), "vocabcraft.reason." + reason);
		if (ServerPlayNetworking.canSend(player, ChallengeCancelPayload.TYPE)) {
			ServerPlayNetworking.send(player, new ChallengeCancelPayload(label, challenge.solution()));
		}
		player.sendSystemMessage(prefix()
				.append(Component.literal("– " + label + ". ").withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(challenge.solution()).withStyle(ChatFormatting.GRAY)));
		scheduler.scheduleNext(player.getUUID(), now);
		return true;
	}

	/** The language the player speaks, for the mod's messages: the known side of their pair. */
	private static String ui(Challenge challenge) {
		return challenge.pair().known().code();
	}

	/** A challenge ready to start: what to ask, the panel icon, and the mob to highlight (mob challenges). */
	private record Built(Challenge challenge, ItemStack icon, LivingEntity mob) {
	}

	/** Builds a challenge of the given type, or empty if there is nothing to ask for it right now. */
	private Optional<Built> build(ChallengeType type, ServerPlayer player, PlayerStats playerStats, LanguagePair pair,
								  Direction direction, long deadline, ThreadLocalRandom random) {
		boolean kana = config.showKanaHint;
		List<String> decks = data.vocab().decksFor(config.enabledDecks, pair);
		return switch (type) {
			case ITEM -> itemFactory.pick(player, playerStats, pair).map(pick -> new Built(
					Challenge.item(pair, pick.entry(), direction, deadline, kana, pick.target()), pick.stack(), null));
			case MOB -> mobFactory.pick(player, playerStats, pair).map(pick -> new Built(
					Challenge.mob(pair, pick.entry(), direction, deadline, kana), pick.icon(), pick.mob()));
			case VOCAB -> pickWord(decks, playerStats, pair, random)
					.map(word -> {
						VocabEntry entry = word.entry();
						List<VocabEntry> synonyms = direction == Direction.TO_TARGET
								? data.vocab().synonyms(entry, decks, pair.known(), pair.target())
								: data.vocab().synonyms(entry, decks, pair.target(), pair.known());
						return new Built(Challenge.vocab(pair, word.deckId(), entry, direction, deadline, kana, synonyms),
								ItemStack.EMPTY, null);
					});
		};
	}

	/**
	 * The next word for the player: with spaced repetition, incremental (easiest decks and most common words
	 * first, no new word while too many are being learned, see {@link SpacedRepetition#pickProgressive});
	 * without it, any word of the decks.
	 */
	private Optional<DeckWord> pickWord(List<String> decks, PlayerStats playerStats, LanguagePair pair,
										 ThreadLocalRandom random) {
		List<SpacedRepetition.Level<DeckWord>> levels = data.vocab().progression(decks, pair).stream()
				.map(deck -> new SpacedRepetition.Level<>(
						deck.words().stream().map(entry -> new DeckWord(deck.id(), entry)).toList(), deck.ordered()))
				.toList();
		if (!config.spacedRepetition) {
			List<DeckWord> all = levels.stream().flatMap(level -> level.words().stream()).toList();
			return all.isEmpty() ? Optional.empty() : Optional.of(all.get(random.nextInt(all.size())));
		}
		return SpacedRepetition.pickProgressive(levels, word -> Challenge.wordKey(word.deckId(), word.entry(), pair),
				playerStats.words, config.reviewPercent, config.newWordLimit, playerStats.lastWord, random);
	}

	private ChallengeType randomType(ThreadLocalRandom random) {
		int roll = random.nextInt(config.itemChallengeWeight + config.vocabChallengeWeight + config.mobChallengeWeight);
		if (roll < config.itemChallengeWeight) {
			return ChallengeType.ITEM;
		}
		return roll < config.itemChallengeWeight + config.vocabChallengeWeight ? ChallengeType.VOCAB : ChallengeType.MOB;
	}

	private void succeed(ServerPlayer player, Challenge challenge, String answer, long now) {
		active.remove(player.getUUID());
		PlayerStats playerStats = stats.get(player.getUUID());
		playerStats.recordCorrect(challenge.wordKey(), challenge.solution(), hinted.remove(player.getUUID()));
		stats.save(player.getUUID());
		Optional<StreakReward> reward = config.streakRewards
				? StreakReward.forStreak(playerStats.streak, config.streakRewardEvery) : Optional.empty();
		reward.ifPresent(r -> StreakRewards.give(player, r));

		// On the panel, the corner shows the streak once it is worth mentioning
		sendResult(player, true, answer, challenge, playerStats.streak >= 2 ? "★ " + playerStats.streak : "");
		if (config.playSounds) {
			if (reward.isPresent()) {
				QuizSounds.streak(player);
			} else {
				QuizSounds.correct(player);
			}
		}
		String ui = ui(challenge);
		String streak = playerStats.streak >= 2 ? Messages.get(ui, "vocabcraft.chat.in_a_row", playerStats.streak) + " " : "";
		player.sendSystemMessage(prefix()
				.append(Component.literal(Messages.get(ui, "vocabcraft.chat.correct") + " " + streak).withStyle(ChatFormatting.GREEN))
				.append(Component.literal(challenge.solution()).withStyle(ChatFormatting.GRAY)));
		reward.ifPresent(r -> player.sendSystemMessage(prefix()
				.append(Component.literal(Messages.get(ui, "vocabcraft.chat.streak_reward", r.streak()) + " ")
						.withStyle(ChatFormatting.GOLD))
				.append(Component.literal(Messages.get(ui, r.tier().messageKey())).withStyle(ChatFormatting.YELLOW))));
		scheduler.scheduleNext(player.getUUID(), now);
	}

	private void fail(ServerPlayer player, Challenge challenge, String answer, boolean timeout, long now) {
		active.remove(player.getUUID());
		Penalty penalty = challenge.type() == ChallengeType.ITEM ? itemPenalty : heartPenalty;
		PenaltyResult result = penalty.apply(player, challenge);
		Component lost = result.text();
		stats.get(player.getUUID()).recordFailure(challenge.wordKey(), challenge.solution(), timeout,
				result.heartsLost(), result.itemsLost());
		stats.save(player.getUUID());
		sendResult(player, false, answer, challenge, lost.getString());
		if (config.playSounds) {
			QuizSounds.wrong(player, result.itemsLost() > 0);
		}
		player.sendSystemMessage(prefix()
				.append(Component.literal(Messages.get(ui(challenge), timeout ? "vocabcraft.chat.times_up" : "vocabcraft.chat.wrong") + " ")
						.withStyle(ChatFormatting.RED))
				.append(Component.literal(challenge.solution() + " ").withStyle(ChatFormatting.GRAY))
				.append(lost.copy().withStyle(ChatFormatting.RED)));
		scheduler.scheduleNext(player.getUUID(), now);
	}

	/** Updates the quiz panel. The chat message is still sent so past answers stay in the chat history. */
	private static void sendResult(ServerPlayer player, boolean correct, String answer, Challenge challenge, String penalty) {
		if (ServerPlayNetworking.canSend(player, ChallengeResultPayload.TYPE)) {
			ServerPlayNetworking.send(player,
					new ChallengeResultPayload(correct, answer.strip(), challenge.solution(), penalty));
		}
	}

	/** True on the ticks where 3, 2 and 1 seconds are left (as shown to the player, without the latency grace). */
	private static boolean isCountdownTick(Challenge challenge, long now) {
		long left = challenge.deadlineTick() - VocabCraftConfig.LATENCY_GRACE_TICKS - now;
		return left > 0 && left <= (long) QuizSounds.COUNTDOWN_SECONDS * VocabCraftConfig.TICKS_PER_SECOND
				&& left % VocabCraftConfig.TICKS_PER_SECOND == 0;
	}

	private static boolean canReceiveChallenge(ServerPlayer player) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private static MutableComponent prefix() {
		return Component.literal("[Vocab Craft] ").withStyle(ChatFormatting.AQUA);
	}
}
