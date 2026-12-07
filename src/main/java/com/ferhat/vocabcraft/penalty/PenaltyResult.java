package com.ferhat.vocabcraft.penalty;

import net.minecraft.network.chat.Component;

/**
 * What a failed challenge cost.
 *
 * @param text       shown to the player, e.g. "-1 ❤" or "-12 Bread"
 * @param heartsLost hearts taken (0 or 1)
 * @param itemsLost  number of items taken
 */
public record PenaltyResult(Component text, int heartsLost, int itemsLost) {
}
