package com.ferhat.vocabcraft.net;

import com.ferhat.vocabcraft.VocabCraftMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client: show a hint for the current challenge on the panel.
 *
 * @param hint e.g. "ta____" or "t_ e__"
 */
public record ChallengeHintPayload(String hint) implements CustomPacketPayload {
	public static final Type<ChallengeHintPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(VocabCraftMod.MOD_ID, "challenge_hint"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeHintPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChallengeHintPayload::hint,
			ChallengeHintPayload::new);

	@Override
	public Type<ChallengeHintPayload> type() {
		return TYPE;
	}
}
