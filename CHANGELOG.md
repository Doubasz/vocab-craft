# Changelog

All notable changes to this project are listed here. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed
- **Incremental difficulty**: new words come from easy to hard. The easiest enabled list first (`words_1`
  before `words_2`, N5 before N4), and the multilingual lists go from the most common words to the least
  common. No new word while a player is still learning 15 or more words (box 1 or 2): they review those
  first. `/vocabcraft config newWordLimit <n>`.
- **Better multilingual lists**: levels follow how common a word is in all five languages (wordfreq data,
  CC BY-SA 4.0) instead of the JLPT level of the Japanese word; 514 words too rare in one language are gone
  (2,644 left, 529 per level). When Wiktionary's first translation is uncommon, the everyday word is used
  (laundry: *lessive*, *linge*, *laverie* instead of *blanchisserie*); a few fixed by hand in
  `tools/word_fixes.json`.
- A player whose language pair has no words in the enabled decks now gets all five multilingual lists
  (easiest first) instead of `words_1` only.

### Added
- **The mod speaks your language**: the quiz panel, chat messages, hints, streak rewards,
  `/vocabcraft language` and `/vocabcraft stats` are in English, French, Spanish, German or Japanese,
  following the language the player speaks (`/vocabcraft language <known> …`). Translated on the server, so
  players without the mod get it too. Operator commands stay in English.
- **Each player chooses their languages**: `/vocabcraft language <known> <target>` (no operator needed),
  `/vocabcraft language` to see them, `/vocabcraft language reset` to use the server's again. Saved with the
  player's stats. `/vocabcraft config language` is now the default for players who haven't chosen. A player
  whose pair has no words in the enabled decks gets `words_1`.
- **Item and mob names in French, Spanish and German** (written by hand, no articles): the 192 curated items
  and 83 mobs now exist in all five languages, so item and mob challenges work for every language pair
  (`pioche en diamant`, `pico de diamante`, `Diamantspitzhacke`; `cochon`, `cerdo`, `Schwein`).
- **Multilingual word lists** `words_1` … `words_5`: 3,187 common words in English, French, Spanish, German and
  Japanese, from Wiktionary's translation tables (CC BY-SA 4.0, see CREDITS.md). Levels follow the JLPT level
  of the Japanese word. Every language pair now has words to learn.
- `/vocabcraft config language` enables `words_1` when the enabled decks have no words for the new pair.
- Words with the same prompt are accepted in both directions: shown 大きい, both "big" and "large" are right.
- `/vocabcraft pause` (or `/vocabcraft stop`) stops all challenges for everyone: running ones end with no
  penalty, and none start until `/vocabcraft resume`. Kept after a restart, shown in `/vocabcraft config`.
  Manual commands (`/vocabcraft vocab`, `trigger`…) still work while paused.
- **Languages** (first step of multi-language support): words can now be in Japanese, English, French,
  Spanish and German. The server picks the players' language and the one they learn with
  `/vocabcraft config language <known> <target>` (default `en ja`, unchanged). Only words that exist in
  both languages are asked. The quiz panel says "Say it in French", etc.
- Custom decks and item/mob lists accept `fr`, `es` and `de` lists next to `en`.
- French, Spanish and German answers ignore accents, capitals and a leading article if the player types one (`le chat` = `chat`);
  German accepts `ae`/`a` for `ä` and `ss` for `ß`.
- `/vocabcraft decks` shows the languages of each deck.

### Changed
- New logo: an open book with speech bubbles in the five languages (あ, A, É, Ñ, Ü), drawn by
  `tools/draw_icon.py`. The mod description now presents it as a mod for learning any of the five languages.
- The death message no longer mentions Japanese: "<player> forgot their words". Translated into French,
  Spanish and German.
- A word in a custom deck needs at least two languages (before: `kana` and `en`).
- The quiz panel packet changed: client and server must both run this version. A client with an older
  version gets the challenges in chat.

## [0.3.0] - 2026-12-14

Minecraft 26.4, mob challenges and Anki import.

### Added
- **Mob challenges**: name a mob within 16 blocks that you can see. It glows during the challenge so you know
  which one is meant, and its spawn egg is the panel icon. Fail and lose a heart. 83 hand-written mob names
  (katakana, or kanji for animals like 牛 and 狼). Counts in stats and spaced repetition like other words.
  `/vocabcraft mob`, and a third value in `/vocabcraft config weights <item> <vocab> [mob]` (default 25).
- **Anki import**: `/vocabcraft import <file> [columns]` turns an Anki export ("Notes in Plain Text") or any
  CSV / TSV in `config/vocabcraft/import/` into a word list. Columns are detected (kana, kanji, English),
  Anki furigana (`食[た]べる`) gives both kanji and reading, HTML and sounds are removed, duplicates merged.
  Click the message to enable the new deck.

### Changed
- Updated to **Minecraft 26.4** (Fabric API 0.169.4+26.4, Loom 1.20, Gradle 9.9.4). Still Java 25.
  The mod no longer loads on 26.3.
- Losing a heart to a failed challenge no longer knocks you back.

## [0.2.0] - 2026-12-07

Learning update: the mod now remembers what you know.

### Added
- **Spaced repetition** (Leitner boxes 1–5): missed words come back more often, mastered words less.
  40% of challenges review words you've seen, the rest are new. Never the same word twice in a row.
  Also applies to the items in your inventory. `/vocabcraft config spacedRepetition | reviewPercent`.
- **Hints**: the first syllable (to Japanese) or the first letter of each word (to English), shown next to
  the prompt at half time or when you type `?` in chat. A hinted right answer keeps the streak but doesn't
  move the word up a box. `/vocabcraft config hints auto|ask|off`.
- **Streak rewards**: every 5 right answers in a row (configurable), Regeneration (5), Regeneration II (10),
  then Regeneration II + 2 golden hearts (15, 20…), with a special sound. The panel shows your streak (★ 5).
  `/vocabcraft config streakRewards true|false`, `/vocabcraft config streakRewards every <n>`.
- **`/vocabcraft stats [player]`**: answered, accuracy, wrong / too slow / skipped / hints, current and best
  streak, hearts and items lost, words to relearn / learning / mastered, and your 5 most missed words.
  Saved per world and per player in `<world>/vocabcraft/players/`. Everyone can use it; the other commands
  stay operator-only.
- **Sounds**: a bell when a challenge starts, a 3-2-1 countdown tick, a chime when you're right and a low note
  when you're wrong (plus a breaking sound when you lose the item). Interface volume slider;
  `/vocabcraft config sounds false` to turn them off.
- `/vocabcraft skip [players]`: ends a challenge with no penalty and shows the answer.
- `/vocabcraft reload`: re-reads `config.json`, the word lists and the item names without restarting, and
  lists any problems in chat.
- Own damage type for a failed challenge: dying from it shows "<player> forgot their Japanese".
- Your streak is shown in chat when you get several right in a row.
- Mod icon in the mod list.

### Changed
- Protection enchantments no longer reduce the heart penalty (armor already didn't).
- A broken `config.json` is no longer replaced with the defaults on reload; the previous settings are kept.

### Fixed
- Dying during a challenge now clears the quiz panel right away (it stayed until the timer ran out).

## [0.1.0] - 2026-11-30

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
