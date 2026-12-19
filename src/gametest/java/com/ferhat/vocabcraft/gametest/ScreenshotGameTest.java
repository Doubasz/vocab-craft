package com.ferhat.vocabcraft.gametest;

import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.challenge.Direction;
import com.ferhat.vocabcraft.client.hud.ClientChallengeState;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.net.ChallengeStartPayload;
import com.ferhat.vocabcraft.vocab.Deck;
import com.ferhat.vocabcraft.vocab.ItemDictionary;
import com.ferhat.vocabcraft.vocab.Term;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import com.ferhat.vocabcraft.vocab.VocabRepository;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;


import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Plays a few scripted challenges in a real client and takes screenshots for the mod page:
 * ./gradlew runClientGameTest → build/run/clientGameTest/screenshots/.
 * Commands and answers are typed in chat like a player would; the right answer is looked up in the mod's own
 * word lists from the prompt shown on the panel.
 */
public class ScreenshotGameTest implements FabricClientGameTest {
	private static final int CHAT_FADE_TICKS = 220;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				// Cheats on, so the commands typed in chat work
				.adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
			world.getConnection().waitForChunksRender();
			chat(context, "/gamemode survival");
			chat(context, "/time set 1000");
			chat(context, "/weather clear");
			chat(context, "/effect give @s minecraft:resistance infinite 4 true");
			chat(context, "/vocabcraft pause");
			chat(context, "/vocabcraft config spacedRepetition false");
			chat(context, "/vocabcraft config decks words_1 jlpt_n5");
			chat(context, "/vocabcraft language fr es");
			context.getInput().lookAt(0, 10);
			clearChat(context);

			// 1-4: French speaker learning Spanish: question, hint, typing, right answer
			ChallengeStartPayload challenge = start(context, "/vocabcraft vocab", false);
			context.takeScreenshot("1_question_fr_es");
			chat(context, "?");
			context.waitTicks(10);
			context.takeScreenshot("2_hint");
			String answer = answer(challenge, LanguagePair.of("fr", "es"));
			openChatAndType(context, answer);
			context.takeScreenshot("3_typing");
			send(context);
			context.waitTicks(15);
			context.takeScreenshot("4_correct");
			context.waitTicks(CHAT_FADE_TICKS);

			// 5: English speaker learning Japanese, wrong answer
			chat(context, "/vocabcraft language en ja");
			clearChat(context);
			start(context, "/vocabcraft vocab", true);
			context.takeScreenshot("5_question_en_ja");
			chat(context, "banana");
			context.waitTicks(15);
			context.takeScreenshot("6_wrong_en_ja");
			context.waitTicks(CHAT_FADE_TICKS);

			// 7: item challenge in German
			chat(context, "/vocabcraft language en de");
			chat(context, "/give @s minecraft:diamond_pickaxe");
			clearChat(context);
			start(context, "/vocabcraft item", false);
			context.takeScreenshot("7_item_en_de");
			chat(context, "/vocabcraft skip");
			context.waitTicks(CHAT_FADE_TICKS);

			// 8: mob challenge in French: a cow right in front of the player
			chat(context, "/vocabcraft language en fr");
			// A clear patch of grass in front of the player, so the cow is in sight whatever the world looks like
			chat(context, "/fill ~-3 ~ ~1 ~3 ~4 ~7 minecraft:air");
			chat(context, "/fill ~-3 ~-1 ~1 ~3 ~-1 ~7 minecraft:grass_block");
			chat(context, "/summon minecraft:cow ~ ~ ~4 {NoAI:1b, Rotation:[180f, 0f]}");
			context.getInput().lookAt(0, 15);
			clearChat(context);
			start(context, "/vocabcraft mob", false);
			context.waitTicks(10);
			context.takeScreenshot("8_mob_en_fr");
			chat(context, "/vocabcraft skip");
			context.waitTicks(40);

			// 9: stats, with the chat open so the whole message shows
			chat(context, "/vocabcraft language fr es");
			clearChat(context);
			chat(context, "/vocabcraft stats");
			context.getInput().pressKey(options -> options.keyChat);
			context.waitForScreen(ChatScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("9_stats_fr");
			context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		}
	}

	/** Runs the command and waits for the panel; retries (skipping) until the prompt is in the wanted language. */
	private static ChallengeStartPayload start(ClientGameTestContext context, String command, boolean promptIsTarget) {
		for (int attempt = 0; attempt < 8; attempt++) {
			ClientChallengeState.clear();
			chat(context, command);
			context.waitFor(minecraft -> ClientChallengeState.challenge() != null, 100);
			ChallengeStartPayload challenge = ClientChallengeState.challenge();
			if (challenge.promptIsTarget() == promptIsTarget) {
				context.waitTicks(10);
				return challenge;
			}
			chat(context, "/vocabcraft skip");
			context.waitTicks(20);
			clearChat(context);
		}
		throw new AssertionError("no challenge in the wanted direction");
	}

	/** Finds the word on the panel in the word lists and returns a form the mod accepts. */
	private static String answer(ChallengeStartPayload shown, LanguagePair pair) {
		Direction direction = shown.promptIsTarget() ? Direction.FROM_TARGET : Direction.TO_TARGET;
		List<VocabEntry> entries = new ArrayList<>();
		VocabRepository vocab = VocabRepository.load(null);
		for (String id : VocabRepository.BUNDLED_DECKS) {
			vocab.deck(id).map(Deck::words).ifPresent(entries::addAll);
		}
		entries.addAll(ItemDictionary.loadCurated().entries().values());
		entries.addAll(ItemDictionary.loadMobs().entries().values());
		for (VocabEntry entry : entries) {
			if (!entry.has(pair.known().code(), pair.target().code())) {
				continue;
			}
			Challenge challenge = Challenge.vocab(pair, "screenshot", entry, direction, Long.MAX_VALUE, false, List.of());
			if (!challenge.prompt().equals(shown.prompt())) {
				continue;
			}
			Optional<Term> term = entry.term(challenge.answerLanguage().code());
			Set<String> candidates = new LinkedHashSet<>();
			term.ifPresent(t -> {
				if (t.reading() != null) {
					candidates.add(t.reading());
				}
				candidates.addAll(t.forms());
			});
			for (String candidate : candidates) {
				if (challenge.isCorrect(candidate)) {
					return candidate;
				}
			}
		}
		throw new AssertionError("no answer found for " + shown.prompt());
	}

	/** Types a line in chat and sends it, like a player. */
	private static void chat(ClientGameTestContext context, String text) {
		openChatAndType(context, text);
		send(context);
		context.waitTicks(5);
	}

	/** Removes the chat lines left by setup commands and retries, so the screenshots only show the quiz. */
	private static void clearChat(ClientGameTestContext context) {
		context.runOnClient(minecraft -> minecraft.gui.hud.getChat().clearMessages(false));
	}

	/** Sends what is typed in the open chat box, as the Enter key does, and closes it. */
	private static void send(ClientGameTestContext context) {
		context.runOnClient(minecraft -> {
			if (minecraft.gui.screen() instanceof ChatScreen chat) {
				if (chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox box) {
					String typed = box.getValue();
					box.setValue("");  // the chat keeps a draft otherwise, and the next line would be appended to it
					chat.handleChatInput(typed, true);
				}
				minecraft.gui.setScreen(null);
			}
		});
		context.waitForScreen(null);
	}

	private static void openChatAndType(ClientGameTestContext context, String text) {
		context.getInput().pressKey(options -> options.keyChat);
		context.waitForScreen(ChatScreen.class);
		context.getInput().typeChars(text);
		context.waitTicks(2);
	}
}
