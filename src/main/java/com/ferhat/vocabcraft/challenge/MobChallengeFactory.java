package com.ferhat.vocabcraft.challenge;

import com.ferhat.vocabcraft.config.VocabCraftConfig;
import com.ferhat.vocabcraft.language.LanguagePair;
import com.ferhat.vocabcraft.stats.PlayerStats;
import com.ferhat.vocabcraft.stats.SpacedRepetition;
import com.ferhat.vocabcraft.vocab.VocabData;
import com.ferhat.vocabcraft.vocab.VocabEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Picks a mob the player can see, within {@link #RADIUS} blocks, that has a name in both languages of the pair
 * in mobs_curated.json.
 */
public final class MobChallengeFactory {
	/** How far a mob can be, in blocks. */
	public static final double RADIUS = 16;

	private final VocabCraftConfig config;
	private final VocabData data;

	public MobChallengeFactory(VocabCraftConfig config, VocabData data) {
		this.config = config;
		this.data = data;
	}

	/**
	 * A candidate: the mob, its name, and its spawn egg as the panel icon (empty if it has none).
	 */
	public record Pick(LivingEntity mob, VocabEntry entry, ItemStack icon) {
	}

	/**
	 * Returns a mob to ask about, or empty if no named mob is in sight. Several of the same kind count once,
	 * the nearest one is the one that glows. With spaced repetition, kinds whose name the player misses
	 * come up more often.
	 */
	public Optional<Pick> pick(ServerPlayer player, PlayerStats stats, LanguagePair pair) {
		List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(RADIUS),
				entity -> entity.isAlive() && !(entity instanceof Player) && player.hasLineOfSight(entity));
		// One candidate per kind of mob: the nearest
		Map<String, Pick> byKind = new LinkedHashMap<>();
		nearby.stream()
				.sorted((a, b) -> Double.compare(player.distanceToSqr(a), player.distanceToSqr(b)))
				.forEach(entity -> {
					String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
					data.mobs().get(typeId).filter(entry -> entry.has(pair.known().code(), pair.target().code()))
							.ifPresent(entry -> byKind.putIfAbsent(typeId,
							new Pick(entity, entry, spawnEgg(typeId))));
				});
		List<Pick> candidates = new ArrayList<>(byKind.values());
		if (candidates.isEmpty()) {
			return Optional.empty();
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		if (!config.spacedRepetition) {
			return Optional.of(candidates.get(random.nextInt(candidates.size())));
		}
		List<Pick> others = candidates.stream().filter(pick -> !key(pick, pair).equals(stats.lastWord)).toList();
		List<Pick> choices = others.isEmpty() ? candidates : others;
		return SpacedRepetition.weighted(choices, pick -> SpacedRepetition.weight(stats.words.get(key(pick, pair))), random);
	}

	/** Makes the mob glow until the challenge ends, so the player knows which one is meant. */
	public static void highlight(LivingEntity mob, int ticks) {
		mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
	}

	private static String key(Pick pick, LanguagePair pair) {
		return Challenge.wordKey(Challenge.MOBS_KEY, pick.entry(), pair);
	}

	/** "minecraft:zombie" → a zombie spawn egg, or empty for mobs without one. */
	private static ItemStack spawnEgg(String typeId) {
		Identifier egg = Identifier.tryParse(typeId + "_spawn_egg");
		return egg == null ? ItemStack.EMPTY
				: BuiltInRegistries.ITEM.getOptional(egg).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}
}
