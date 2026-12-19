# Vocab Craft

<img src="src/main/resources/assets/vocabcraft/icon.png" alt="Vocab Craft logo: an open book with speech bubbles showing あ, A, É, Ñ and Ü" width="128" align="right">

Learn a language while you play Minecraft: **Japanese, English, French, Spanish or German**, from any of
them to any other. Every so often the game stops you with a quick vocabulary quiz. Answer in time, or pay
for it. On a server, each player picks their own languages.

- **Vocab challenge**: translate a common word (2,644 words in all five languages, plus 7,833 Japanese
  words from the JLPT lists N5 to N1). Fail and you **lose a heart**.
- **Item challenge**: name an item from your inventory in the language you learn. Fail and you **lose the item**.
- **Mob challenge**: name a mob near you; it glows so you know which one. Fail and you **lose a heart**.

All three work in both directions: *"Say it in Spanish: chat"* → `gato`, or *"Say it in French: gato"*
→ `chat`. Japanese accepts romaji, kana or kanji: *"Say it in Japanese: water"* → `mizu` / `みず` / `水`.
After every challenge the full answer is shown (`gato = chat`), so even a miss teaches you something.

| | |
|---|---|
| ![A French speaker learning Spanish: the quiz panel asks "Dis-le en espagnol"](docs/screenshots/4-correct.png) | ![A mob challenge: the cow glows and the panel asks for its name in French](docs/screenshots/8-mob-french.png) |
| ![A wrong answer to a Japanese word costs a heart](docs/screenshots/6-wrong-answer.png) | ![An item challenge: name the diamond pickaxe in German or lose it](docs/screenshots/7-item-german.png) |

It's built to make you actually learn:

- **Spaced repetition**: the words you miss come back more often, the ones you know fade out.
- **Hints** when you're stuck, at half time or by typing `?`.
- **Streak rewards**: regeneration and golden hearts for right answers in a row.
- **Stats** per world: accuracy, streaks, your most missed words.
- **Your own words**: import your Anki decks or any CSV and get quizzed on them.

| | |
|---|---|
| Minecraft | 26.4 (Java Edition) |
| Loader | [Fabric](https://fabricmc.net/) 0.20.1 or newer + [Fabric API](https://modrinth.com/mod/fabric-api) |
| License | [MIT](LICENSE) |

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.
2. Put these two jars in your `.minecraft/mods` folder:
   - `vocab-craft-<version>.jar`
   - [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4
3. Start the game with the Fabric profile.

**Multiplayer:** the mod must be on the **server**, which runs the quiz. Players should install it too, so
they get the quiz panel. Players without it still get the questions, hints and results in chat.

**Updating:** replace the old jar. Your settings, stats and progress are kept, and new settings are added with
their defaults. On a server, players need the same version as the server for the quiz panel (1.0.0 with
1.0.0). Version 0.3.0 and later need Minecraft 26.4; on 26.3, stay on 0.2.0.

## How to play

A challenge appears in a panel at the top of the screen, with a timer bar:

```
┃ [icon] SAY IT IN JAPANESE                 12s
┃        water   hint: mi__
┃ ███████████████░░░░░░░░░░░░░░░░
┃ > mizu_
```

Press **T** (chat), type your answer and press **Enter**. Your answer is hidden from chat. The game keeps
running while you think, so find a safe spot.

| Result | What happens |
|---|---|
| Correct | Green panel, the answer is shown |
| Wrong or too slow | Red panel, the answer is shown, and you pay the penalty |
| Vocab or mob challenge failed | You lose one heart. Armor and Protection don't help, and it doesn't knock you back. |
| Item challenge failed | You lose the item, even if you moved it to another slot. Dropped it or put it in a chest? You lose a heart instead. |

- A mob challenge only happens when a mob is within 16 blocks and in sight. The mob **glows** during the
  challenge, so you know which one is meant (everyone can see it glow), and its spawn egg is the panel icon.
- No challenges happen in creative or spectator mode.
- Dying during a challenge cancels it with no penalty.
- A bell rings when a challenge starts and a tick counts down the last 3 seconds. The sounds follow the
  **Interface** volume slider.

### What counts as a correct answer

Answers are compared by sound, not by exact spelling:

- **Japanese**: romaji, hiragana, katakana or kanji all work. `taberu`, `たべる`, `タベル` and `食べる` are
  the same answer.
  - Long vowels can be written any common way: `gakkou`, `gakkō` and `gakkoo` all match.
  - Both romaji systems work: `shi`/`si`, `tsu`/`tu`, `fu`/`hu`, `ja`/`zya`, and `shinbun`/`shimbun`.
  - Vowel length that changes the meaning still counts: `obasan` (aunt) is not `obaasan` (grandmother).
- **English**: capitals, punctuation and a leading *to*, *a*, *an* or *the* are ignored, so `eat` = `to eat`.
- **French, Spanish, German**: capitals, punctuation and accents are ignored, so `cafe` = `café` and `arbol` =
  `árbol`. Words are asked without articles, but typing one is fine: `le chat` = `chat`. In German,
  `ä`/`ö`/`ü` can be typed `a` or `ae`, and `ß` as `ss`.
- **"Say it in English"** also accepts the reading: 食べる → `to eat` or `taberu`.
- Any word with the same meaning in your word lists is accepted, both ways: "blue" → `ao` (青) or `aoi` (青い),
  and 大きい → `big` or `large`.

### Hints

Stuck? A hint appears next to the prompt at half time, or right away if you type `?` in chat:

- **Say it in Japanese**: the first syllable of the answer, `water` (mizu) → `mi__`.
- **Other languages**: the first letter of each word, `食べる` → `t_ e__`, `chat` → `g___` (gato).

A right answer after a hint still counts and keeps your streak, but the word doesn't move up a box in
spaced repetition. Change it with `/vocabcraft config hints auto|ask|off`.

### Streak rewards

Get several right in a row and you're rewarded (every 5 by default):

| Streak | Reward |
|---|---|
| 5 | Regeneration for 5 s (about 1 heart) |
| 10 | Regeneration II for 5 s (about 2 hearts) |
| 15, 20, … | Regeneration II for 5 s + 2 golden hearts for 30 s |

A wrong answer or a timeout resets the streak; skipping doesn't.

### Spaced repetition

The mod remembers how well you know each word (Leitner system). Every word you've seen sits in a box
from 1 to 5: a miss sends it back to box 1, a right answer moves it up one box. When a challenge comes:

- 40% of the time, it's a word you've already seen. A word in box 1 comes up 16 times more often than a
  word in box 5, so the words you miss come back soon and the ones you know fade out.
- The rest of the time, it's a new word, and new words come **from easy to hard**: the easiest enabled list
  first (`words_1` before `words_2`, N5 before N4), and in the multilingual lists the most common words first
  (*et*, *mais*, *temps*… long before *civière*).
- No new word while you're still learning 15 or more words (box 1 or 2): you review those until you know
  them. `/vocabcraft config newWordLimit <n>` changes the number.
- Never the same word twice in a row.

Items in your inventory work the same way: the ones whose name you miss are asked about more often.

### Your stats

Type `/vocabcraft stats` (no cheats needed):

```
Vocab Craft stats: Steve
  Answered: 42  (31 correct, 74%)
  Wrong: 7  ·  Too slow: 4  ·  Skipped: 1  ·  Hints: 6
  Streak: 3  (best 9)
  Lost: 8 ❤  ·  23 items
  Words: 47 seen  ·  5 to relearn  ·  30 learning  ·  12 mastered
  Most missed:
    会う = au / to meet  3/4 missed
```

Stats are saved per world and per player, in `<world>/vocabcraft/players/`.

## Commands

Everyone can use `/vocabcraft stats` and `/vocabcraft language`. All other commands need operator rights;
in singleplayer, that means a world with cheats enabled. Settings are saved right away.

**Each player picks their own languages**, so on one server a French speaker can learn Spanish while a
friend learns Japanese from English:

| Command | What it does |
|---|---|
| `/vocabcraft language` | Shows your languages and how many words you have |
| `/vocabcraft language fr es` | You speak French and learn Spanish (codes: `en`, `fr`, `es`, `de`, `ja`) |
| `/vocabcraft language reset` | Back to the server's default languages |

Your choice is saved with your stats in that world. If the server's word lists have nothing for your pair
(only JLPT decks enabled and you learn French), you get the `words_1`…`words_5` lists automatically, easiest
words first.

The mod talks to you **in the language you speak**: the quiz panel (*DIS-LE EN ESPAGNOL*), the chat
messages (*✓ Bravo !*), hints, `/vocabcraft language` and `/vocabcraft stats`. This works even without the
mod on your side, since the server translates. Operator commands stay in English.

Operator commands:

| Command | What it does |
|---|---|
| `/vocabcraft stats` | Your results in this world |
| `/vocabcraft stats <player>` | Another player's results (operators only) |
| `/vocabcraft trigger` | Start a challenge now |
| `/vocabcraft vocab` / `item` / `mob` | Start a vocab / item / mob challenge now |
| `/vocabcraft pause` (or `stop`) | Stop all challenges for everyone until `resume`. Running ones end with no penalty. Kept after a restart. |
| `/vocabcraft resume` | Start challenges again; the next one comes after the normal interval |
| `/vocabcraft skip [players]` | End a challenge with no penalty and show the answer |
| `/vocabcraft reload` | Re-read `config.json`, the word lists and the item names without restarting |
| `/vocabcraft import <file> [columns]` | Turn an Anki export into a word list (see [Import from Anki](#import-from-anki)) |
| `/vocabcraft decks` | List the word lists, ✓ = enabled |
| `/vocabcraft config` | Show the current settings |

**What you're asked**

| Command | What it does |
|---|---|
| `/vocabcraft config levels n5 n4` | JLPT levels to be quizzed on |
| `/vocabcraft config decks <id> …` | Word lists to be quizzed on, including your own |
| `/vocabcraft config weights 30 70 20` | How often item, vocab and mob challenges come up (mob is optional) |
| `/vocabcraft config itemNames curated` | `curated`: the built-in item list. `all`: also every game item, if you generated the file (see [Development](#development)) |
| `/vocabcraft config showKana true` | Show the reading next to kanji: `食べる (たべる)` |

**Timing and difficulty**

| Command | What it does |
|---|---|
| `/vocabcraft config interval 300` | Seconds between challenges |
| `/vocabcraft config interval 180 480` | A random time between 180 and 480 seconds |
| `/vocabcraft config language en fr` | Default languages for players who haven't picked their own: `en`, `fr`, `es`, `de`, `ja` |
| `/vocabcraft config timeLimit 20` | Seconds to answer |
| `/vocabcraft config itemPenalty stack` | What you lose on a failed item challenge: `one` item, the whole `stack`, or `all` of that item |
| `/vocabcraft config hints auto` | `auto` (at half time, or with `?`), `ask` (only with `?`) or `off` |

**Learning and rewards**

| Command | What it does |
|---|---|
| `/vocabcraft config spacedRepetition false` | Every word equally likely, instead of missed words coming back more often |
| `/vocabcraft config reviewPercent 40` | Share of challenges that review words you've seen (the rest are new) |
| `/vocabcraft config newWordLimit 15` | No new word while a player is still learning this many words |
| `/vocabcraft config streakRewards false` | Turn streak rewards off |
| `/vocabcraft config streakRewards every 5` | A streak reward every 5 right answers in a row |
| `/vocabcraft config sounds false` | Turn the quiz sounds off |

## Configuration

Settings live in `config/vocabcraft/config.json`. You can edit it by hand, then run `/vocabcraft reload`
(or restart). Values out of range are corrected. If the file has a mistake, reload keeps the previous
settings and tells you what's wrong.

| Setting | Default | Meaning |
|---|---|---|
| `minIntervalSeconds` / `maxIntervalSeconds` | `180` / `480` | Time between challenges: a random value in between (3–8 minutes) |
| `joinGraceSeconds` | `60` | Time before the first challenge after joining |
| `retrySeconds` | `30` | Retry delay when a challenge can't start (dead, creative, spectator) |
| `timeLimitSeconds` | `15` | Time to answer |
| `knownLanguage` / `targetLanguage` | `en` / `ja` | The players' language and the one they learn |
| `showKanaHint` | `false` | Show the kana reading next to kanji |
| `hints` | `AUTO` | `AUTO`, `ASK` or `OFF` |
| `playSounds` | `true` | Quiz sounds (start bell, countdown, result) |
| `spacedRepetition` | `true` | Missed words come back more often |
| `reviewPercent` | `40` | With spaced repetition: % of challenges that review a word you've seen |
| `newWordLimit` | `15` | With spaced repetition: no new word while a player is learning this many (box 1–2) |
| `streakRewards` / `streakRewardEvery` | `true` / `5` | Rewards for right answers in a row |
| `itemChallengeWeight` / `vocabChallengeWeight` / `mobChallengeWeight` | `50` / `50` / `25` | Chance of each challenge type. With no named mob in sight, another type is asked instead. |
| `itemPenaltyMode` | `STACK` | `ONE`, `STACK` or `ALL_OF_TYPE` |
| `itemNames` | `ALL` | `CURATED` or `ALL` |
| `enabledDecks` | `["jlpt_n5"]` | Word lists to draw from |

## Word lists

The built-in lists:

| Deck | Words |
|---|---|
| `jlpt_n5` | 675 |
| `jlpt_n4` | 633 |
| `jlpt_n3` | 2,137 |
| `jlpt_n2` | 1,736 |
| `jlpt_n1` | 2,652 |

Multilingual lists, in English, French, Spanish, German and Japanese, for any language pair:

| Deck | Words | Level |
|---|---|---|
| `words_1` | 529 | the most common words: *and, time, to eat, water, house* |
| `words_2` | 529 | |
| `words_3` | 529 | |
| `words_4` | 529 | |
| `words_5` | 528 | the least common: *stretcher, swirl, saucepan* |

They come from [Wiktionary](https://en.wiktionary.org)'s translation tables (CC BY-SA 4.0) and are generated by
`tools/build_wiktionary_decks.py`: 猫 = cat = chat = gato = Katze. Levels follow how common a word is in its
least common language ([wordfreq](https://github.com/rspeer/wordfreq) data, CC BY-SA 4.0), words too rare in
one of the languages are left out, and each list goes from most to least common. When Wiktionary's translation is
uncommon (*blanchisserie* for laundry), the everyday word is used (*lessive*, *linge*, *laverie*); a few are fixed
by hand in `tools/word_fixes.json`. The JLPT decks are Japanese–English only, so when you pick another language
pair, `/vocabcraft config language` enables `words_1`…`words_5` for you if needed.
When one English word has two meanings in the lists, the prompt says which: *cold (illness)*.

With several decks enabled, new words come from the easiest one until you've seen all of it, then the
next; reviews mix words from all of them. Without spaced repetition, any word of any enabled deck can come.

Item challenges use a hand-written list of 192 common items: tools, armor, food, blocks, materials and dyes.
Mob challenges use a hand-written list of 83 mobs, from ゾンビ (zombie) to 北極熊 (polar bear).
Both lists have every item and mob in all five languages (`pioche en diamant`, `pico de diamante`,
`Diamantspitzhacke`), so item and mob challenges work for any language pair.

### Your own word lists

Put a `.json` file in `config/vocabcraft/decks/`. The file name is the deck id:

```json
{
  "title": "Food",
  "words": [
    { "kanji": "寿司", "kana": "すし", "en": ["sushi"] },
    { "kana": "ラーメン", "en": ["ramen", "noodles"] },
    { "kanji": "足", "kana": "あし", "alt": ["脚"], "en": ["foot", "leg"] }
  ]
}
```

- `kana` and `en` are required. The first English meaning is the one asked.
- `kanji` is optional.
- `alt` lists other accepted spellings.
- `romaji` is optional; it is generated from the kana.

Words can also be in **French, Spanish or German**, with `fr`, `es` and `de` lists (the first form is the one
shown). A word needs at least two languages, and is only asked to players learning one of its languages
from another. Write words without articles (`chat`, not `le chat`); a player who types one is still right:

```json
{
  "title": "Animals",
  "words": [
    { "id": "cat", "kanji": "猫", "kana": "ねこ", "en": ["cat"], "fr": ["chat"], "es": ["gato"], "de": ["Katze"] },
    { "id": "dog", "en": ["dog"], "fr": ["chien"], "de": ["Hund"] }
  ]
}
```

Run `/vocabcraft reload` to load it, then enable it with `/vocabcraft config decks food jlpt_n5`.
A broken file is skipped and reported (in chat after a reload, and in the game log) instead of crashing the game.

### Import from Anki

1. In Anki: **File → Export**, choose **Notes in Plain Text (.txt)**, and export the deck.
   A CSV or TSV file from anywhere else works too.
2. Put the file in `config/vocabcraft/import/` (the folder is created the first time the game starts).
3. In game: `/vocabcraft import <file>` (press Tab to see the files). Names with spaces need quotes:
   `/vocabcraft import "Core 2k.txt"`.
4. Click **[Click to enable it]** in the message, or use `/vocabcraft config decks …`.

The columns are detected: a column of kana is the reading, a column with kanji the written form, a column
in English the meaning. Anki's furigana (`食[た]べる`) gives both the kanji and the reading. HTML and sounds
are removed. If the detection is wrong, give the columns yourself, counting from 1:

```
/vocabcraft import "Core 2k.txt" kanji=1 kana=2 en=4
```

The deck is saved as `config/vocabcraft/decks/<name>.json`, so you can edit it later. Importing the same
file again replaces it. Rows without a kana reading or an English meaning are skipped.

## Development

You need JDK 25. Gradle picks it up automatically if it is installed.

| Command | What it does |
|---|---|
| `./gradlew runClient` | Start Minecraft with the mod (dev settings: `run/config/vocabcraft/`) |
| `./gradlew runServer` | Start a local dedicated server (set `eula=true` in `run/eula.txt` the first time) |
| `./gradlew test` | Run the unit tests |
| `./gradlew build` | Build the jar into `build/libs/` |
| `./gradlew runClientGameTest` | Open the game, play scripted challenges (French, Japanese, item, mob, stats) and save screenshots to `build/run/clientGameTest/screenshots/` (`src/gametest/`) |

Data tools, in Python:

- `python tools/build_jlpt_decks.py`: rebuilds the JLPT decks from a pinned version of the source lists.
- `python tools/build_item_names.py`: generates the Japanese name of **every** game item into
  `run/config/vocabcraft/items_vanilla.json`, for `itemNames all`. It needs `pip install -r tools/requirements.txt`.
  - The names are Mojang's translations, so the file is **for personal use only** and is never bundled in the mod.
  - To use it in your normal game, copy it to `.minecraft/config/vocabcraft/`.

The code is organized by feature under `src/main/java/com/ferhat/vocabcraft/`:

| Package | Contents |
|---|---|
| `challenge` | Scheduling, challenges, answer checking, hints, sounds |
| `text` | Kana conversion and answer matching |
| `vocab` | Decks and item names |
| `stats` | Player stats and spaced repetition |
| `penalty` | Heart and item penalties |
| `reward` | Streak rewards |
| `command` | `/vocabcraft` |
| `config` | `config.json` |
| `net` | Server → client packets |
| `client/hud` (in `src/client`) | The quiz panel |

The server decides everything; the client only shows the panel.

## Credits

The Japanese word lists come from community JLPT lists. The multilingual lists (`words_1`…`words_5`) come from
[Wiktionary](https://en.wiktionary.org) and are licensed under CC BY-SA 4.0. See [CREDITS.md](CREDITS.md) for
sources and licenses.

## License

[MIT](LICENSE) © 2026 Ferhat, except the `words_*` decks (CC BY-SA 4.0, see [CREDITS.md](CREDITS.md)).
