"""
Builds the bundled multilingual decks (src/main/resources/vocabcraft/decks/words_1..N.json): common words in
English, French, Spanish, German and Japanese, from the translation tables of English Wiktionary.

Source: English Wiktionary (https://en.wiktionary.org), CC BY-SA 4.0, through the machine-readable extract by
kaikki.org / wiktextract (https://kaikki.org/dictionary/English/). The output decks are CC BY-SA 4.0 too:
keep the attribution in CREDITS.md.

How a word is chosen:
- English entries (noun, verb, adjective, adverb…) whose FIRST translation table (the main sense) has
  French, Spanish, German and Japanese.
- In each language, the first translation that is not slang, vulgar, humorous, archaic, rare, regional…, plus up
  to two more accepted forms. If that first one is uncommon and another is much more common, the common one
  goes first (word frequencies from wordfreq). Feminine variants of a masculine noun (chatte, gata) are left out.
- Japanese: the translation must be in the bundled JLPT decks with the same reading, and its JLPT meanings must
  include the English word. That checks the word is common and the sense is right (not 大人 "adult" for
  "big") and gives a kana reading.
- Difficulty: how common the word is in its LEAST common language (Zipf frequency from wordfreq, CC BY-SA 4.0).
  Words rarer than MIN_ZIPF in any language are dropped (blanchisserie). The rest are split into LEVELS decks
  of the same size, most common first, and each deck lists its words from most to least common: the mod
  introduces new words in that order.
- tools/word_fixes.json replaces the forms of a word in some languages, for translations that are correct but
  not what people say (laundry → lessive, linge, laverie instead of blanchisserie).
- The first translation table (sense) that passes these checks is used, for every language.
- Words are stored without articles ("chat", not "le chat"); the mod accepts a typed article anyway.

Needs the wordfreq package: pip install -r tools/requirements.txt

Usage (from the project root):
    python tools/build_wiktionary_decks.py                       # stream the extract (3.4 GB download)
    python tools/build_wiktionary_decks.py --source FILE         # read a downloaded copy of the extract
                                                                 # (more reliable: curl -C - can resume it)
    python tools/build_wiktionary_decks.py --extract FILE        # save the translation tables to FILE too
    python tools/build_wiktionary_decks.py --translations FILE   # reuse a FILE saved by --extract
"""
import argparse
import json
import re
import sys
import urllib.request
from pathlib import Path

from wordfreq import zipf_frequency

ROOT = Path(__file__).resolve().parent.parent
DECKS = ROOT / "src" / "main" / "resources" / "vocabcraft" / "decks"
URL = "https://kaikki.org/dictionary/English/kaikki.org-dictionary-English.jsonl"
LANGS = {"French": "fr", "Spanish": "es", "German": "de", "Japanese": "ja"}
POS = {"noun", "verb", "adj", "adv", "num", "pron", "intj", "prep", "conj"}
LEVELS = 5
MAX_ALTERNATIVES = 2
# Zipf frequency: 3 = once per million words, 4 = ten times… Below this in any language, a word is too rare
MIN_ZIPF = 3.0
# A main form below COMMON_ZIPF is replaced by an alternative at least MUCH_MORE_COMMON higher
COMMON_ZIPF = 3.5
MUCH_MORE_COMMON = 0.5
FIXES = ROOT / "tools" / "word_fixes.json"

# Translations with one of these tags are not offered as answers
BAD_TAGS = {
    "slang", "vulgar", "humorous", "archaic", "obsolete", "rare", "dated", "nonstandard", "dialectal",
    "colloquial", "informal", "derogatory", "offensive", "euphemistic", "honorific", "humble", "literary",
    "poetic", "figuratively", "childish", "Internet", "jargon", "pejorative", "regional", "uncommon",
    "proscribed", "error-lua-exec", "historical", "abbreviation", "familiar", "Latin-America", "Spain",
}
# Regional tags are capitalized ("Alemannic-German", "Costa-Rica"); these capitalized tags are fine
GOOD_CAPITALIZED_TAGS = set()
BRACKETS = re.compile(r"[()\[\]{}/,;:!?]")
KANA = re.compile(r"^[぀-ヿー]+$")
READINGS = re.compile(r"\s*[,/;、]\s*")
MAX_NOTE = 24


def extract(lines, out=None):
    """English entries → first three translation tables, for the four languages (a compact dict each)."""
    for line in lines:
        if '"translations"' not in line:
            continue
        e = json.loads(line)
        if e.get("pos") not in POS or e.get("lang_code") != "en":
            continue
        groups, order = {}, []
        # Most entries keep translations in each sense, some at the top level: senses come in their order
        rows = list(e.get("translations", []))
        for sense in e.get("senses", []):
            rows.extend(sense.get("translations", []))
        for t in rows:
            sense = t.get("sense") or ""
            if sense not in groups:
                if len(order) >= 3:
                    continue
                groups[sense] = []
                order.append(sense)
            code = LANGS.get(t.get("lang"))
            if code and t.get("word"):
                groups[sense].append({k: t[k] for k in ("word", "roman", "alt", "tags") if t.get(k)} | {"code": code})
        if not order:
            continue
        entry = {"word": e["word"], "pos": e["pos"], "groups": [{"sense": s, "rows": groups[s]} for s in order]}
        if out:
            out.write(json.dumps(entry, ensure_ascii=False) + "\n")
        yield entry


def stream_lines():
    request = urllib.request.Request(URL, headers={"User-Agent": "vocab-list-builder/1.0"})
    with urllib.request.urlopen(request) as response:
        for raw in response:
            yield raw.decode("utf-8")


def load_jlpt():
    """Japanese written form → list of (level 1..5 where 1 = N5, kanji or None, kana, English meanings)."""
    words = {}
    for n in range(5, 0, -1):
        deck = json.loads((DECKS / f"jlpt_n{n}.json").read_text(encoding="utf-8"))
        for w in deck["words"]:
            meanings = {english_key(m) for m in w["en"]}
            for form in [w.get("kanji") or w["kana"]] + [a for a in w.get("alt", []) if not KANA.match(a)]:
                words.setdefault(form, []).append((6 - n, w.get("kanji"), w["kana"], meanings))
    return words


def english_key(meaning):
    """"to eat (food)" → "eat": lower case, no notes, no leading to/a/an/the."""
    text = re.sub(r"\([^)]*\)", "", meaning).lower().strip()
    return re.sub(r"^(to|a|an|the) ", "", text).strip()


def clean(row):
    tags = row.get("tags", [])
    if any(tag in BAD_TAGS or (tag[:1].isupper() and tag not in GOOD_CAPITALIZED_TAGS) for tag in tags):
        return False
    word = row["word"]
    # Not word pieces like "-ísimo" or "Kreis-"
    return (not BRACKETS.search(word) and len(word) <= 30 and word.strip() == word
            and not word.startswith("-") and not word.endswith("-"))


def latin_forms(rows, pos, code):
    """The most common form first, then up to MAX_ALTERNATIVES more; no feminine variants of a masculine noun."""
    forms = []
    main_gender = None
    for row in rows:
        if not clean(row):
            continue
        tags = set(row.get("tags", []))
        if not forms:
            main_gender = tags & {"masculine", "feminine", "neuter"}
        elif pos == "noun" and main_gender == {"masculine"} and tags == {"feminine"}:
            continue
        if row["word"] not in forms:
            forms.append(row["word"])
    # Wiktionary's first translation is usually the best one; replace it only when it is uncommon and another
    # is much more common (blanchisserie → lessive). Plain frequency would pick near-synonyms (salaire for reward).
    if len(forms) > 1 and frequency(forms[0], code) < COMMON_ZIPF:
        best = max(forms[1:], key=lambda form: frequency(form, code))
        if frequency(best, code) >= frequency(forms[0], code) + MUCH_MORE_COMMON:
            forms.remove(best)
            forms.insert(0, best)
    return forms[:MAX_ALTERNATIVES + 1]


def frequency(text, code):
    """Zipf frequency (0 to about 8) of a word or phrase; Japanese is not used (it needs a tokenizer)."""
    return zipf_frequency(text, code)


def difficulty_score(word):
    """How common the word is in its least common language: higher = easier."""
    english = re.sub(r"^to |\s*\(.*\)$", "", word["en"][0])
    return min([frequency(english, "en")] + [frequency(word[code][0], code) for code in ("fr", "es", "de")])


def japanese(rows, jlpt, english):
    """The first clean translation found in the JLPT decks with the same reading and with the English word among
    its JLPT meanings: (level, kanji, kana) or None.
    - The reading check avoids homographs: 兆 "trillion" (ちょう) is not the JLPT 兆 "omen" (きざし).
    - The meaning check avoids wrong senses: the only table of "big" is "adult" (大人), whose JLPT meaning is
      "adult", not "big"."""
    for row in rows:
        if not clean(row):
            continue
        for level, kanji, kana, meanings in jlpt.get(row["word"], []):
            if english_key(english) in meanings and same_reading(row, kana):
                return level, kanji, kana
    return None


def same_reading(row, kana):
    """True if Wiktionary's reading of the row (kana in "alt", or romaji in "roman") is the JLPT kana."""
    expected = loose(to_romaji(kana))
    # Several readings can be listed: "sakana, uo"
    if row.get("alt") and any(KANA.match(alt.strip()) for alt in READINGS.split(row["alt"])):
        return any(loose(to_romaji(alt.strip())) == expected for alt in READINGS.split(row["alt"]))
    if row.get("roman"):
        return any(loose(roman) == expected for roman in READINGS.split(row["roman"]))
    return True  # no reading given: trust the JLPT one


# Hiragana / katakana → Hepburn romaji, only to compare readings
_KANA = dict(zip(
    "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをん"
    "がぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽ",
    "a i u e o ka ki ku ke ko sa shi su se so ta chi tsu te to na ni nu ne no ha hi fu he ho ma mi mu me mo "
    "ya yu yo ra ri ru re ro wa o n ga gi gu ge go za ji zu ze zo da ji zu de do ba bi bu be bo pa pi pu pe po"
    .split()))
_SMALL = {"ゃ": "ya", "ゅ": "yu", "ょ": "yo", "ぁ": "a", "ぃ": "i", "ぅ": "u", "ぇ": "e", "ぉ": "o"}


def to_romaji(kana):
    text = "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in kana)
    out, double = "", False
    for c in text:
        if c == "っ":
            double = True
            continue
        if c in _SMALL and out:
            syllable = _SMALL[c]
            out = out[:-1] + (syllable[-1] if out[-2:-1] in ("h", "j") else syllable) if out.endswith("i") else out + syllable
            continue
        r = _KANA.get(c, "-" if c == "ー" else c)
        if double and r:
            r = r[0] + r
            double = False
        out += r
    return out


def loose(romaji):
    """Ignores spaces, case, long-vowel spellings and particles' spelling, to compare two romanizations."""
    r = romaji.lower().replace("ō", "o").replace("ū", "u").replace("ā", "a").replace("ē", "e").replace("ī", "i")
    r = re.sub(r"[^a-z]", "", r)
    for long, short in (("ou", "o"), ("oo", "o"), ("uu", "u"), ("aa", "a"), ("ii", "i"), ("ee", "e"), ("ei", "e")):
        r = r.replace(long, short)
    return r.replace("m", "n").replace("-", "")


def build(entries, jlpt):
    words = {}
    for entry in entries:
        key = (entry["word"], entry["pos"])
        if key in words:  # several etymologies: keep the first
            continue
        # The first translation table (sense) with a verified Japanese word and all three other languages
        ja = forms = None
        for index, group in enumerate(entry["groups"]):
            by_lang = {code: [r for r in group["rows"] if r["code"] == code] for code in LANGS.values()}
            ja = japanese(by_lang["ja"], jlpt, entry["word"])
            forms = {code: latin_forms(by_lang[code], entry["pos"], code) for code in ("fr", "es", "de")}
            if ja is not None and all(forms.values()):
                break
        else:
            continue
        en = ("to " + entry["word"]) if entry["pos"] == "verb" else entry["word"]
        _, kanji, kana = ja
        word = {"id": f"{entry['word']}|{entry['pos']}"}
        if kanji:
            word["kanji"] = kanji
        word["kana"] = kana
        word |= {"en": [en], "fr": forms["fr"], "es": forms["es"], "de": forms["de"], "sense": group["sense"]}
        words[key] = word
    apply_fixes(words.values())
    unique = remove_duplicates(words.values())
    add_sense_notes(unique)
    return unique


def remove_duplicates(words):
    """"three" the number and "three" the noun are the same question: keep the first."""
    seen, unique = set(), []
    for word in words:
        key = (word["en"][0], word.get("kanji") or word["kana"])
        if key not in seen:
            seen.add(key)
            unique.append(word)
    return unique


def apply_fixes(words):
    """tools/word_fixes.json: {"laundry|noun": {"fr": ["lessive", "linge", "laverie"]}} replaces those forms."""
    fixes = json.loads(FIXES.read_text(encoding="utf-8")) if FIXES.exists() else {}
    by_id = {word["id"]: word for word in words}
    for word_id, languages in fixes.items():
        if word_id.startswith("_"):
            continue
        if word_id not in by_id:
            print(f"word_fixes.json: no word {word_id}", file=sys.stderr)
            continue
        by_id[word_id].update(languages)


def add_sense_notes(words):
    """When one English word has several meanings in the decks ("cold": 風邪 the illness, 冷たい the temperature),
    each gets a short note so the prompt is clear: "cold (illness)". A lone English word gets none."""
    by_english = {}
    for word in words:
        by_english.setdefault(word["en"][0], []).append(word)
    for same in by_english.values():
        japanese_forms = {w.get("kanji") or w["kana"] for w in same}
        for word in same:
            note = sense_note(word.pop("sense"))
            if len(japanese_forms) > 1 and note:
                word["en"][0] += f" ({note})"


def sense_note(sense):
    """"illness — see also flu, catarrh" → "illness"; "law: insurance document" → "insurance document"."""
    note = sense.split(" — ")[0].split(";")[0].split(": ")[-1].strip()
    return note if 0 < len(note) <= MAX_NOTE and "(" not in note else None


def write(words):
    source = ("English Wiktionary (https://en.wiktionary.org), CC BY-SA 4.0, via kaikki.org/wiktextract;"
              " word frequencies from wordfreq (https://github.com/rspeer/wordfreq), CC BY-SA 4.0")
    counts = []
    scored = sorted(((difficulty_score(w), w["id"], w) for w in words), key=lambda t: (-t[0], t[1]))
    kept = [w for score, _, w in scored if score >= MIN_ZIPF]
    print(f"dropped {len(scored) - len(kept)} words rarer than Zipf {MIN_ZIPF} in some language")
    size = -(-len(kept) // LEVELS)
    for level in range(1, LEVELS + 1):
        level_words = kept[(level - 1) * size:level * size]  # most common first
        deck = {"id": f"words_{level}", "title": f"Common words {level}", "order": "easiest-first",
                "license": "CC BY-SA 4.0", "source": source, "words": level_words}
        path = DECKS / f"words_{level}.json"
        with path.open("w", encoding="utf-8", newline="\n") as f:
            f.write("{\n")
            for key in ("id", "title", "order", "license", "source"):
                f.write(f' {json.dumps(key)}: {json.dumps(deck[key], ensure_ascii=False)},\n')
            f.write(' "words": [\n')
            f.write(",\n".join("  " + json.dumps(w, ensure_ascii=False) for w in level_words))
            f.write("\n ]\n}\n")
        counts.append(len(level_words))
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--source", type=Path, help="a downloaded kaikki.org-dictionary-English.jsonl")
    parser.add_argument("--translations", type=Path, help="translation tables saved earlier with --extract")
    parser.add_argument("--extract", type=Path, help="also save the translation tables to this file")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    jlpt = load_jlpt()
    if args.translations:
        with args.translations.open(encoding="utf-8") as f:
            words = build((json.loads(line) for line in f), jlpt)
    else:
        out = args.extract.open("w", encoding="utf-8") if args.extract else None
        try:
            if args.source:
                with args.source.open(encoding="utf-8") as source:
                    words = build(extract(source, out), jlpt)
            else:
                words = build(extract(stream_lines(), out), jlpt)
        finally:
            if out:
                out.close()
    counts = write(words)
    print("words per level:", ", ".join(f"words_{i + 1}: {c}" for i, c in enumerate(counts)))


if __name__ == "__main__":
    main()
