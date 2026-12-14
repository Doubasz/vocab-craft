package com.ferhat.vocabcraft.language;

import java.util.Objects;

/**
 * Who learns what: the language the player already speaks and the one they learn.
 *
 * @param known  shown in prompts and accepted when translating from the target ("cat")
 * @param target the language being learned ("猫")
 */
public record LanguagePair(Language known, Language target) {
	/** What the mod did before Phase 8: English speakers learning Japanese. */
	public static final LanguagePair DEFAULT = new LanguagePair(Languages.ENGLISH, Languages.JAPANESE);

	public LanguagePair {
		Objects.requireNonNull(known, "known");
		Objects.requireNonNull(target, "target");
		if (known == target) {
			throw new IllegalArgumentException("known and target language must differ: " + known.code());
		}
	}

	/** The pair for two codes, or {@link #DEFAULT} if a code is unknown or both are the same. */
	public static LanguagePair of(String knownCode, String targetCode) {
		Language known = Languages.get(knownCode).orElse(null);
		Language target = Languages.get(targetCode).orElse(null);
		return known == null || target == null || known == target ? DEFAULT : new LanguagePair(known, target);
	}

	/** "en>ja" */
	@Override
	public String toString() {
		return known.code() + ">" + target.code();
	}
}
