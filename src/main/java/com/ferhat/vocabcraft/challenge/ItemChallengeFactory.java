package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.config.VocabCraftConfig;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.stats.PlayerStats;
import com.ferhat.vocabcraft.stats.SpacedRepetition;
import com.ferhat.vocabcraft.vocab.ItemDictionary;
import com.ferhat.vocabcraft.vocab.ItemNames;
import com.ferhat.vocabcraft.vocab.VocabData;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Picks a random inventory item that has a name in both languages of the pair, in the dictionary chosen by
 * {@code itemNames}.
 */
public final class ItemChallengeFactory {
	private final VocabCraftConfig config;
	private final VocabData data;

	public ItemChallengeFactory(VocabCraftConfig config, VocabData data) {
		this.config = config;
		this.data = data;
	}

	/** A candidate: the item at stake and the word for it. */
	public record Pick(ItemTarget target, ItemStack stack, VocabEntry entry) {
	}

	/**
	 * Returns an eligible item from hotbar, main inventory, armor and offhand, or empty if there is none.
	 * With spaced repetition, items whose name the player often misses come up more often.
	 */
	public Optional<Pick> pick(ServerPlayer player, PlayerStats stats, LanguagePair pair) {
		ItemDictionary dictionary = config.itemNames == ItemNames.CURATED ? data.curatedItems() : data.allItems();
		Inventory inventory = player.getInventory();
		List<Pick> candidates = new ArrayList<>();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
			int finalSlot = slot;
			dictionary.get(itemId).filter(entry -> entry.has(pair.known().code(), pair.target().code()))
					.ifPresent(entry -> candidates.add(new Pick(
					new ItemTarget(finalSlot, stack.getItem(), stack.getCount()), stack.copy(), entry)));
		}
		if (candidates.isEmpty()) {
			return Optional.empty();
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		if (!config.spacedRepetition) {
			return Optional.of(candidates.get(random.nextInt(candidates.size())));
		}
		// Not the same item twice in a row, if there is another choice
		List<Pick> others = candidates.stream().filter(pick -> !key(pick, pair).equals(stats.lastWord)).toList();
		List<Pick> choices = others.isEmpty() ? candidates : others;
		return SpacedRepetition.weighted(choices, pick -> SpacedRepetition.weight(stats.words.get(key(pick, pair))), random);
	}

	private static String key(Pick pick, LanguagePair pair) {
		return Challenge.wordKey(Challenge.ITEMS_KEY, pick.entry(), pair);
	}
}
