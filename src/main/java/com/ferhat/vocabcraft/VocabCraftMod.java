package com.ferhat.vocabcraft;

import com.ferhat.vocabcraft.challenge.ChallengeManager;
import com.ferhat.vocabcraft.challenge.ChallengeScheduler;
import com.ferhat.vocabcraft.challenge.ItemChallengeFactory;
import com.ferhat.vocabcraft.challenge.MobChallengeFactory;
import com.ferhat.vocabcraft.command.VocabCraftCommand;
import com.ferhat.vocabcraft.config.VocabCraftConfig;
import com.ferhat.vocabcraft.net.VocabCraftNetworking;
import com.ferhat.vocabcraft.stats.PlayerStatsStore;
import com.ferhat.vocabcraft.vocab.ItemDictionary;
import com.ferhat.vocabcraft.vocab.VocabData;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

public class VocabCraftMod implements ModInitializer {
	public static final String MOD_ID = "vocabcraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		Path configDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
		VocabCraftConfig config = VocabCraftConfig.load(configDir.resolve("config.json"));
		VocabData data = VocabData.load(configDir);
		unknownDecks(config, data).forEach(id -> LOGGER.warn("Unknown deck in config: {}", id));
		PlayerStatsStore stats = new PlayerStatsStore();
		ChallengeManager challengeManager = new ChallengeManager(
				config, new ChallengeScheduler(config), new ItemChallengeFactory(config, data),
				new MobChallengeFactory(config, data), data, stats);

		VocabCraftNetworking.registerPayloads();
		warnUnknownItems(data.curatedItems());
		warnUnknownMobs(data.mobs());

		// Stats belong to the world: <world>/vocabcraft/players/<uuid>.json
		ServerLifecycleEvents.SERVER_STARTED.register(server ->
				stats.open(server.getWorldPath(LevelResource.ROOT).resolve(MOD_ID).resolve("players")));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stats.close());

		ServerTickEvents.END_SERVER_TICK.register(challengeManager::tick);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				challengeManager.onJoin(handler.getPlayer(), server.getTickCount()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				challengeManager.onDisconnect(handler.getPlayer()));

		// Chat answers: returning false cancels the message, so the answer never reaches chat.
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
				!challengeManager.onAnswer(sender, message.signedContent(), sender.level().getServer().getTickCount()));

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				VocabCraftCommand.register(dispatcher, challengeManager, config, data));

		LOGGER.info("Vocab Craft loaded ({} item names, {} decks: {} words)", data.allItems().entries().size(),
				data.vocab().decks().size(), data.wordCount());
	}

	/** Enabled deck ids that don't exist (typo in the config, or a custom deck file that was removed). */
	public static List<String> unknownDecks(VocabCraftConfig config, VocabData data) {
		return config.enabledDecks.stream().filter(id -> data.vocab().deck(id).isEmpty()).toList();
	}

	/** Typos in items_curated.json would silently never match, so report them at startup. */
	/** Same for mobs_curated.json: a typo would make that mob never asked. */
	private static void warnUnknownMobs(ItemDictionary dictionary) {
		for (String mobId : dictionary.entries().keySet()) {
			Identifier id = Identifier.tryParse(mobId);
			if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
				LOGGER.warn("Unknown mob in mobs_curated.json: {}", mobId);
			}
		}
	}

	private static void warnUnknownItems(ItemDictionary dictionary) {
		for (String itemId : dictionary.entries().keySet()) {
			Identifier id = Identifier.tryParse(itemId);
			if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
				LOGGER.warn("Unknown item in items_curated.json: {}", itemId);
			}
		}
	}
}
