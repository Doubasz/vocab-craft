package com.ferhat.vocabcraft.penalty;

import com.ferhat.vocabcraft.VocabCraftMod;
import com.ferhat.vocabcraft.challenge.Challenge;
import com.ferhat.vocabcraft.config.VocabCraftConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/**
 * Removes one heart with the vocabcraft:quiz_fail damage type
 * (data/vocabcraft/damage_type/quiz_fail.json). Its tags make armor and Protection useless against it,
 * and dying from it shows "&lt;player&gt; forgot their Japanese".
 */
public final class HeartPenalty implements Penalty {
	public static final ResourceKey<DamageType> QUIZ_FAIL =
			ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(VocabCraftMod.MOD_ID, "quiz_fail"));

	/** What the penalty returns, shown as "-1 ❤". */
	public static final String LOST_TEXT = "-1 ❤";

	@Override
	public Component apply(ServerPlayer player, Challenge challenge) {
		DamageSource source = new DamageSource(
				player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(QUIZ_FAIL));
		player.hurtServer(player.level(), source, VocabCraftConfig.HEART_PENALTY_DAMAGE);
		return Component.literal(LOST_TEXT);
	}
}
