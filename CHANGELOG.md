# Changelog

All notable changes to this project are listed here. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
- Mod icon in the in-game mod list.
- Own damage type for a failed challenge: dying from it shows "<player> forgot their Japanese".
- Quiz sounds: a bell when a challenge starts, a 3-2-1 countdown tick, a reward sound when you're right and
  a low note when you're wrong (plus a breaking sound when you lose the item). Turn them off with
  `/vocabcraft config sounds false`, or down with the "Interface" volume slider.

- `/vocabcraft skip [players]`: ends a challenge with no penalty and shows the answer.
- `/vocabcraft reload`: re-reads `config.json`, the word lists and the item names without restarting, and
  lists any problems in chat. A broken `config.json` keeps the previous settings.

- `/vocabcraft stats [player]`: answered, accuracy, wrong / too slow / skipped, current and best streak,
  hearts and items lost, and your 5 most missed words. Saved per world and per player in
  `<world>/vocabcraft/players/`. Everyone can see their own stats; the other commands stay operator-only.
- **Spaced repetition** (Leitner boxes 1–5): missed words come back more often, mastered words less;
  40% of challenges review seen words, the rest are new (`reviewPercent`). Never the same word twice in a row.
  Also applies to the items in your inventory. `/vocabcraft config spacedRepetition | reviewPercent`.
- **Hints**: the first syllable (to Japanese) or the first letter of each word (to English), shown next to
  the prompt at half time or when you type `?` in chat. A hinted right answer keeps the streak but doesn't
  move the word up a box. `/vocabcraft config hints auto|ask|off`; hints used are counted in `/vocabcraft stats`.
- **Streak rewards**: every 5 right answers in a row (configurable), Regeneration (5), Regeneration II (10),
  then Regeneration II + 2 golden hearts (15, 20…), with a special sound. The panel shows your streak (★ 5).
  `/vocabcraft config streakRewards true|false`, `/vocabcraft config streakRewards every <n>`.
- `/vocabcraft stats` shows how many words are to relearn, learning and mastered.
- Your streak is shown in chat when you get several right in a row.

### Changed
- Dying during a challenge now clears the quiz panel right away (it stayed until the timer ran out).
- Protection enchantments no longer reduce the heart penalty (armor already didn't).

### Fixed
- The mod icon file was ignored by git, so builds from a fresh clone had no icon.

## [0.1.0] - unreleased

First public version, for Minecraft 26.3 (Fabric).

### Added
- Random challenges every 3–8 minutes (configurable), with a quiz panel at the top of the screen and a timer bar.
- **Vocab challenges** from the JLPT N5–N1 lists (7,833 words). Fail and lose a heart.
- **Item challenges** about an item in your inventory (192 hand-written item names). Fail and lose the item;
  moving it does not save it, and dropping it costs a heart instead.
- Both directions: English → Japanese and Japanese → English.
- Smart answer matching: romaji (Hepburn or Kunrei), hiragana, katakana or kanji; long vowels written any
  common way; English ignores capitals, punctuation and to/a/an/the; synonyms within your levels are accepted.
- Commands: `/vocabcraft trigger | vocab | item | decks | config …`.
- Settings saved in `config/vocabcraft/config.json`.
- Custom word lists in `config/vocabcraft/decks/`.
- Players without the mod on a server still get the questions in chat.
