package com.ferhat.vocabcraft.vocab;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnkiImporterTest {
	private static AnkiImporter.Result read(String text) throws IOException {
		return AnkiImporter.read(new StringReader(text), Optional.empty());
	}

	@Test
	void ankiPlainTextExportWithHeaders() throws IOException {
		AnkiImporter.Result result = read("""
				#separator:tab
				#html:true
				#columns:Expression	Reading	Meaning
				食べる	たべる	to eat
				水	みず	water<br>cold water
				ラーメン	ラーメン	ramen
				""");
		assertEquals(new AnkiImporter.Columns(0, 1, 2), result.columns());
		assertEquals(3, result.words().size());
		AnkiImporter.Word taberu = result.words().getFirst();
		assertEquals("食べる", taberu.kanji());
		assertEquals("たべる", taberu.kana());
		assertEquals(List.of("to eat"), taberu.en());
		assertEquals(List.of("water; cold water", "water", "cold water"), result.words().get(1).en());
		assertNull(result.words().get(2).kanji(), "a kana-only word has no kanji");
	}

	@Test
	void columnsInAnyOrderAreDetected() throws IOException {
		AnkiImporter.Result result = read("""
				water,水,みず
				to eat,食べる,たべる
				""");
		assertEquals(new AnkiImporter.Columns(1, 2, 0), result.columns());
		assertEquals("みず", result.words().getFirst().kana());
	}

	@Test
	void furiganaGivesKanjiAndKana() throws IOException {
		AnkiImporter.Result result = read("""
				食[た]べる	to eat
				日本[にほん] 語[ご]	Japanese (language)
				お 茶[ちゃ]	tea
				""");
		assertEquals(new AnkiImporter.Columns(0, 0, 1), result.columns());
		assertEquals("食べる", result.words().get(0).kanji());
		assertEquals("たべる", result.words().get(0).kana());
		assertEquals("日本語", result.words().get(1).kanji());
		assertEquals("にほんご", result.words().get(1).kana());
		assertEquals("お茶", result.words().get(2).kanji());
		assertEquals("おちゃ", result.words().get(2).kana());
	}

	@Test
	void furiganaReadings() {
		assertEquals("たべもの", AnkiImporter.furiganaReading("食[た]べ物[もの]"));
		assertEquals("おちゃ", AnkiImporter.furiganaReading("お茶[ちゃ]"));
		assertEquals("食べ物", AnkiImporter.furiganaBase("食[た]べ 物[もの]"));
	}

	@Test
	void htmlSoundsAndEntitiesAreRemoved() {
		assertEquals("to eat & drink", AnkiImporter.clean("<b>to eat</b> &amp; drink[sound:taberu.mp3]"));
		assertEquals("water; cold water", AnkiImporter.clean("<div>water</div><div>cold water</div>"));
		assertEquals("a b", AnkiImporter.clean("a&nbsp;&nbsp;b"));
	}

	@Test
	void csvQuotingIsRespected() {
		assertEquals(List.of("水", "みず", "water, cold water", "say \"hi\""),
				AnkiImporter.splitRow("水,みず,\"water, cold water\",\"say \"\"hi\"\"\"", ','));
	}

	@Test
	void meaningsAreSplitButNotInsideParentheses() {
		assertEquals(List.of("to eat, to consume (food, formal)", "to eat", "to consume"),
				AnkiImporter.meanings("to eat, to consume (food, formal)"));
		assertTrue(AnkiImporter.meanings("みず").isEmpty(), "no Latin letters: not a meaning");
	}

	@Test
	void headerRowAndRowsWithoutReadingAreSkipped() throws IOException {
		AnkiImporter.Result result = read("""
				Kanji;Kana;English
				水;みず;water
				猫;;cat
				犬;いぬ;dog
				""");
		assertEquals(2, result.words().size());
		assertEquals(2, result.skipped());
	}

	@Test
	void duplicatesAreMerged() throws IOException {
		AnkiImporter.Result result = read("""
				水	みず	water
				水	みず	cold water
				""");
		assertEquals(1, result.words().size());
		assertEquals(1, result.merged());
		assertEquals(List.of("water", "cold water"), result.words().getFirst().en());
	}

	@Test
	void explicitColumns() throws IOException {
		AnkiImporter.Columns columns = AnkiImporter.parseColumns("en=1 kana=3 kanji=2");
		assertEquals(new AnkiImporter.Columns(1, 2, 0), columns);
		assertEquals("kanji=2 kana=3 en=1", columns.describe());
		AnkiImporter.Result result = AnkiImporter.read(new StringReader("water\t水\tみず\n"), Optional.of(columns));
		assertEquals("水", result.words().getFirst().kanji());
	}

	@Test
	void badMappingsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> AnkiImporter.parseColumns("kana=2"));
		assertThrows(IllegalArgumentException.class, () -> AnkiImporter.parseColumns("kana=0 en=1"));
		assertThrows(IllegalArgumentException.class, () -> AnkiImporter.parseColumns("reading=1 en=2"));
	}

	@Test
	void undetectableFileExplainsWhatToDo() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> read("水\t食べる\n"));
		assertTrue(e.getMessage().contains("kana=2"));
	}

	@Test
	void outputIsAValidDeck() throws IOException {
		AnkiImporter.Result result = read("食べる\tたべる\tto eat\nラーメン\tラーメン\tramen\n");
		String json = AnkiImporter.toDeckJson("My deck", "my-deck.txt", result.words());
		Deck deck = VocabRepository.parse(new StringReader(json), "my_deck");
		assertEquals("My deck", deck.title());
		assertEquals(2, deck.words().size());
		assertEquals(List.of("taberu"), deck.words().getFirst().romaji(), "romaji generated on load");
	}
}
