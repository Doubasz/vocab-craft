package com.ferhat.vocabcraft.net;

import com.ferhat.vocabcraft.VocabCraftMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client: the challenge ended without a result and without a penalty (skipped, or the player died).
 *
 * @param reason   short label for the panel corner, e.g. "skipped"
 * @param solution full answer, e.g. "食べる = taberu / to eat"
 */
public record ChallengeCancelPayload(String reason, String solution) implements CustomPacketPayload {
	public static final Type<ChallengeCancelPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(VocabCraftMod.MOD_ID, "challenge_cancel"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeCancelPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChallengeCancelPayload::reason,
			ByteBufCodecs.STRING_UTF8, ChallengeCancelPayload::solution,
			ChallengeCancelPayload::new);

	@Override
	public Type<ChallengeCancelPayload> type() {
		return TYPE;
	}
}
