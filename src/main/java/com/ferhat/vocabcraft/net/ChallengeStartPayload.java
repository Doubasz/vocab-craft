package com.ferhat.vocabcraft.net;

import com.ferhat.vocabcraft.VocabCraftMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Server → client: a challenge started, show the quiz panel.
 *
 * @param uiLanguage     code of the language the player speaks: the panel's texts are in it
 * @param answerLanguage code of the language to answer in ("ja"): the panel says "say it in Japanese"
 * @param promptIsTarget the prompt is in the language being learned (shown in a different color)
 * @param prompt         the word to translate
 * @param timeLimitTicks visual countdown length; the server deadline is the one that counts
 * @param icon           the item at stake, or {@link ItemStack#EMPTY} for a vocab challenge
 */
public record ChallengeStartPayload(String uiLanguage, String answerLanguage, boolean promptIsTarget, String prompt, int timeLimitTicks,
									ItemStack icon)
		implements CustomPacketPayload {
	public static final Type<ChallengeStartPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(VocabCraftMod.MOD_ID, "challenge_start_v3"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeStartPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChallengeStartPayload::uiLanguage,
			ByteBufCodecs.STRING_UTF8, ChallengeStartPayload::answerLanguage,
			ByteBufCodecs.BOOL, ChallengeStartPayload::promptIsTarget,
			ByteBufCodecs.STRING_UTF8, ChallengeStartPayload::prompt,
			ByteBufCodecs.VAR_INT, ChallengeStartPayload::timeLimitTicks,
			ItemStack.OPTIONAL_STREAM_CODEC, ChallengeStartPayload::icon,
			ChallengeStartPayload::new);

	@Override
	public Type<ChallengeStartPayload> type() {
		return TYPE;
	}
}
