/*******************************************************************************
 * Copyright (c) 2021 Kichwa Coders Canada Inc. and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.insjang.terminal.internal.emulator;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import io.github.insjang.terminal.connector.Logger;
import io.github.insjang.terminal.control.TerminalDirectory;
import io.github.insjang.terminal.model.ITerminalTextData;
import io.github.insjang.terminal.model.TerminalStyle;
import io.github.insjang.terminal.model.TerminalTextDataFactory;
import org.eclipse.swt.SWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class VT100EmulatorTest {

	private static final int WINDOW_COLUMNS = 80;
	private static final int WINDOW_LINES = 24;
	private static final String CLEAR_CURSOR_TO_EOL = "\033[K";
	private static final String CURSOR_POSITION_TOP_LEFT = "\033[H";
	private static final String CLEAR_ENTIRE_SCREEN_AND_SCROLLBACK = "\033[3J";
	private static final String CLEAR_ENTIRE_SCREEN = "\033[2J";
	private static final String SCROLL_REVERSE = "\033M";

	private static String TITLE_ST_BEL(String title) {
		return "\033]0;" + title + "\007";
	}

	private static String TITLE_ST_ESC_BACKSLASH(String title) {
		return "\033]0;" + title + "\033\\";
	}

	private static String TITLE(String title) {
		return TITLE_ST_BEL(title);
	}

	private static String SCROLL_REGION(int startRow, int endRow) {
		return "\033[" + startRow + ";" + endRow + "r";
	}

	private static final String ALTERNATE_SCREEN_ON = "\u001b[?1049h";
	private static final String ALTERNATE_SCREEN_OFF = "\u001b[?1049l";

	/**
	 * Set the cursor position to line/column. Note that this is the logical
	 * line and column, so 1, 1 is the top left.
	 */

	private static String CURSOR_POSITION(int line, int column) {
		return "\033[" + line + ";" + column + "H";
	}

	@BeforeAll
	public static void beforeAll() {
		Logger.setUnderTest(true);
	}

	@AfterAll
	public static void afterAll() {
		Logger.setUnderTest(false);
	}

	private ITerminalTextData data;

	private MockTerminalControlForText control = new MockTerminalControlForText();

	private VT100Emulator emulator;

	@BeforeEach
	public void before() {
		data = TerminalTextDataFactory.makeTerminalTextData();
		emulator = new VT100Emulator(data, control, null);
		emulator.resetState();
		emulator.setDimensions(WINDOW_LINES, WINDOW_COLUMNS);
	}

	private Reader input(String... input) {
		StringReader reader = new StringReader(String.join("", input));
		emulator.setInputStreamReader(reader);
		return reader;
	}

	private void run(String... input) {
		Reader reader = input(input);
		emulator.processText();
		try {
			assertEquals(-1, reader.read());
		} catch (IOException e) {
			throw new RuntimeException("Wrap exception so that run can be called in functions", e);
		}
	}

	/**
	 * Convert the data's char arrays into a string that can be compared with
	 * an expected array of lines. Each line in the data has its \0 characters
	 * changed to spaces and then stripTrailing is run.
	 *
	 * @param expectedArray lines that are joined with \n before testing against actual
	 */
	private void assertTextEquals(String... expectedArray) {
		int height = data.getHeight();
		StringJoiner sj = new StringJoiner("\n");
		for (int i = 0; i < height; i++) {
			char[] chars = data.getChars(i);
			String line = chars == null ? "" : new String(chars);
			String lineCleanedup = line.replace('\0', ' ');
			String stripTrailing = lineCleanedup.stripTrailing();
			sj.add(stripTrailing);
		}
		String expected = String.join("\n", expectedArray).stripTrailing();
		String actual = sj.toString().stripTrailing();
		assertEquals(expected, actual);
	}

	private void assertTextEquals(List<String> expected) {
		assertTextEquals(expected.toArray(String[]::new));
	}

	private void assertCursorLocation(int line, int column) {
		assertAll(() -> assertEquals(line, data.getCursorLine(), "cursor line"),
				() -> assertEquals(column, data.getCursorColumn(), "cursor column"));
	}

	/**
	 * This tests the test harness ({@link #assertTextEquals(String...)} as much as the code.
	 */
	@Test
	public void testBasicOperaiion() {
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(""));
		run("Hello");
		assertAll(() -> assertCursorLocation(0, 5), () -> assertTextEquals("Hello"));
		emulator.clearTerminal();
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(""));

		// test multiline
		emulator.clearTerminal();
		run("Hello 1\r\nHello 2");
		// test both ways of asserting multiple lines
		assertAll(() -> assertCursorLocation(1, 7), //
				() -> assertTextEquals("Hello 1\nHello 2"), //
				() -> assertTextEquals("Hello 1", "Hello 2"));

		// test with no carriage return
		emulator.clearTerminal();
		run("Hello 1\nHello 2");
		assertTextEquals("Hello 1", "       Hello 2");

		// test \b backspace
		emulator.clearTerminal();
		run("Hello 1");
		assertAll(() -> assertCursorLocation(0, 7), () -> assertTextEquals("Hello 1"));
		run("\b\b");
		assertAll(() -> assertCursorLocation(0, 5), () -> assertTextEquals("Hello 1"));
		run(CLEAR_CURSOR_TO_EOL);
		assertAll(() -> assertCursorLocation(0, 5), () -> assertTextEquals("Hello"));
	}

	@Test
	public void testMultiline() {
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < data.getHeight(); i++) {
			String line = "Hello " + i;
			expected.add(line);
			run(line);
			if (i != data.getHeight() - 1) {
				run("\r\n");
			}
		}
		assertTextEquals(expected);

		// add the final newline and check that the first line has been scrolled away
		run("\r\n");
		expected.remove(0);
		assertTextEquals(expected);
	}

	@Test
	public void testScrollBack() {
		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < 1000; i++) {
			String line = "Hello " + i;
			run(line + "\r\n");
			expected.add(line);
		}
		expected.remove(0);
		assertTextEquals(expected);
	}

	@Test
	public void testCursorPosition() {
		run(CURSOR_POSITION_TOP_LEFT);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(""));
		run("Hello");
		assertAll(() -> assertCursorLocation(0, 5), () -> assertTextEquals("Hello"));
		run(CURSOR_POSITION_TOP_LEFT);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals("Hello"));
		run(CURSOR_POSITION(2, 2));
		assertAll(() -> assertCursorLocation(1, 1), () -> assertTextEquals("Hello"));
		emulator.clearTerminal();

		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < WINDOW_LINES; i++) {
			String line = "Hello " + i;
			run(line + "\r\n");
			expected.add(line);
		}
		assertAll(() -> assertCursorLocation(WINDOW_LINES, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT);
		// because we added WINDOW_LINES number of lines, and ended it with a \r\n the first
		// line we added is now in the scrollback, so the cursor is at line 1
		assertAll(() -> assertCursorLocation(1, 0), () -> assertTextEquals(expected));
		run("Bye           \r\n");
		expected.set(1, "Bye");
		assertAll(() -> assertCursorLocation(2, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT);
		assertAll(() -> assertCursorLocation(1, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION(2, 2));
		assertAll(() -> assertCursorLocation(2, 1), () -> assertTextEquals(expected));
	}

	@Test
	public void testTitle() {
		run( //
				TITLE("TITLE1"), //
				"HELLO", //
				TITLE("TITLE2"));
		assertAll(() -> assertTextEquals("HELLO"),
				() -> assertEquals(List.of("TITLE1", "TITLE2"), control.getAllTitles()));
	}

	@Test
	public void testE3ClearScreenAndScrollback() {
		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < 1000; i++) {
			String line = "Hello " + i;
			run(line + "\r\n");
			expected.add(line);
		}
		expected.remove(0);
		assertAll(() -> assertCursorLocation(999, 0), () -> assertTextEquals(expected));
		run(CLEAR_ENTIRE_SCREEN_AND_SCROLLBACK);
		assertAll(() -> assertTextEquals(""));
	}

	/**
	 * Runs what "clear" command does on modern Linux installs, including E3 extension
	 */
	@Test
	public void testClear() {
		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < 1000; i++) {
			String line = "Hello " + i;
			run(line + "\r\n");
			expected.add(line);
		}
		expected.remove(0);
		assertAll(() -> assertCursorLocation(999, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT + CLEAR_ENTIRE_SCREEN + CLEAR_ENTIRE_SCREEN_AND_SCROLLBACK);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(""));
	}

	@Test
	public void testClearScreenKeepsItInHistory() {
		data.setMaxHeight(1000);
		for (int i = 0; i < 30; i++) {
			run("Hello " + i + "\r\n");
		}
		// what ConPTY sends at the start of every connection on Windows
		run(CLEAR_ENTIRE_SCREEN + "\u001b[m" + CURSOR_POSITION_TOP_LEFT + "prompt$ ");
		int top = data.getHeight() - WINDOW_LINES; // first line of the screen
		assertAll(() -> assertEquals("Hello 29", new String(data.getChars(top - 1)).trim()),
				() -> assertEquals("Hello 0", new String(data.getChars(0)).trim()),
				() -> assertEquals("prompt$", new String(data.getChars(top)).replace('\000', ' ').trim()),
				() -> assertCursorLocation(top, 8)); // the top of the screen, counted in the buffer
	}

	/**
	 * Runs what "up arrow" would send back to terminal in less/man/etc.
	 */
	@Test
	public void testScrollReverseNoScrollback() {
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < WINDOW_LINES; i++) {
			String line = "Hello " + i;
			run(line);
			expected.add(line);
			if (i != data.getHeight() - 1) {
				run("\r\n");
			}
		}
		assertAll(() -> assertCursorLocation(WINDOW_LINES - 1, expected.get(expected.size() - 1).length()),
				() -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(expected));
		run(SCROLL_REVERSE);
		expected.add(0, "");
		expected.remove(expected.size() - 1);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(expected));
	}

	/**
	 * Runs what "up arrow" would send back to terminal in less/man/etc.
	 */
	@Test
	public void testScrollReverse() {
		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < WINDOW_LINES; i++) {
			String line = "Hello " + i;
			run(line);
			expected.add(line);
			run("\r\n");
		}
		assertAll(() -> assertCursorLocation(WINDOW_LINES, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT);
		assertAll(() -> assertCursorLocation(1, 0), () -> assertTextEquals(expected));
		run(SCROLL_REVERSE);
		expected.add(1, "");
		assertAll(() -> assertCursorLocation(1, 0), () -> assertTextEquals(expected));
		run("New text on top line following scroll reverse");
		expected.set(1, "New text on top line following scroll reverse");
		assertAll(() -> assertCursorLocation(1, expected.get(1).length()), () -> assertTextEquals(expected));
	}

	/**
	 * Runs what "up arrow" would send back to terminal in less/man/etc.
	 * but with a scrolling region set
	 */
	@Test
	public void testScrollReverseScrollingRegion() {
		data.setMaxHeight(1000);
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < WINDOW_LINES; i++) {
			String line = "Hello " + i;
			run(line);
			expected.add(line);
			run("\r\n");
		}
		assertAll(() -> assertCursorLocation(WINDOW_LINES, 0), () -> assertTextEquals(expected));
		run(CURSOR_POSITION_TOP_LEFT + "\n");
		assertAll(() -> assertCursorLocation(2, 0), () -> assertTextEquals(expected));
		run(SCROLL_REGION(2, WINDOW_LINES));
		// setting the margins puts the cursor home, as on a VT100; back to the top margin
		assertCursorLocation(1, 0);
		run(CURSOR_POSITION(2, 1));
		run(SCROLL_REVERSE);
		expected.add(2, "");
		assertAll(() -> assertCursorLocation(2, 0), () -> assertTextEquals(expected));
		run("New text on top line following scroll reverse");
		expected.set(2, "New text on top line following scroll reverse");
		assertAll(() -> assertCursorLocation(2, expected.get(2).length()), () -> assertTextEquals(expected));
	}

	@Test
	public void testStringTerminator() {
		run( //
				TITLE_ST_BEL("TITLE1"), //
				"HELLO1", //
				TITLE_ST_ESC_BACKSLASH("TITLE2"), //
				"HELLO2", //
				TITLE_ST_BEL("TITLE3"), //
				"HELLO3", //
				TITLE_ST_ESC_BACKSLASH("TITLE4") //
		);
		assertAll(() -> assertTextEquals("HELLO1HELLO2HELLO3"),
				() -> assertEquals(List.of("TITLE1", "TITLE2", "TITLE3", "TITLE4"), control.getAllTitles()));
	}

	@Test
	public void testMalformedStringTerminator() {
		run( //
				TITLE_ST_ESC_BACKSLASH("TITLE1"), //
				"\033]0;" + "TITLE1" + "\033X", //
				TITLE_ST_ESC_BACKSLASH("TITLE2"), //
				"HELLO" //
		);
		assertAll(() -> assertTextEquals("HELLO"),
				() -> assertEquals(List.of("TITLE1", "TITLE2"), control.getAllTitles()));
	}

	@Test
	public void testEscapeInsideOscStartsNewSequence() {
		// as xterm: ESC not followed by '\' drops the OSC, and "[31m" is a color, not text
		run("\033]0;t\033[31mRED");
		assertAll(() -> assertTextEquals("RED"), () -> assertEquals(List.of(), control.getAllTitles()));
	}

	private static TerminalDirectory dir(String host, String path) {
		return new TerminalDirectory(host, path);
	}

	@Test
	public void testWorkingDirectory() {
		run("\033]7;file://host/home/me\007", "A", //
				"\033]7;file:///tmp/a%20b\033\\", "B", // empty host, ST
				"\033]7;file://localhost/tmp/%ED%95%9C%EA%B8%80%20dir\007", // UTF-8 bytes
				"\033]7;file://h/tmp/\ud55c\uae00 dir+x%25\007", // as sent unencoded, '+' and "%25"
				"\033]7;FILE://h/\007");
		assertAll(() -> assertTextEquals("AB"),
				() -> assertEquals(List.of(dir("host", "/home/me"), dir("", "/tmp/a b"), dir("localhost", "/tmp/\ud55c\uae00 dir"),
						dir("h", "/tmp/\ud55c\uae00 dir+x%"), dir("h", "/")), control.getDirectories()),
				() -> assertEquals(List.of(), control.getAllTitles()));
	}

	@Test
	public void testWorkingDirectoryMalformed() {
		run("\033]7;/tmp\007", // not a URI
				"\033]7;http://h/tmp\007", // not file:
				"\033]7;file://host\007", // no path
				"\033]7;file:///tmp/%zz\007", // bad escape
				"\033]7;file:///tmp/%4\007", // cut escape
				"\033]7;file:///tmp/%FF\007", // not UTF-8
				"\033]7;file:///tmp/%0Aetc\007", // control character
				"\033]7;\007", "\033]\007", "\033]7\007", // empty
				"\033]7;file:///" + "a".repeat(VT100Emulator.MAX_OS_COMMAND) + "\007", // too long
				"OK", "\033]7;file:///ok\007");
		assertAll(() -> assertTextEquals("OK"), () -> assertEquals(List.of(dir("", "/ok")), control.getDirectories()));
	}

	@Test
	public void testWorkingDirectorySplitAcrossReads() {
		run("X\033]7;file://h/tmp/%E");
		run("D%95%9C/y\033");
		run("\\Y");
		assertAll(() -> assertTextEquals("XY"), () -> assertEquals(List.of(dir("h", "/tmp/\ud55c/y")), control.getDirectories()));
	}

	@Test
	public void testNotifications() {
		run("A\007B", // bell
				"\033]9;Build done\007", // iTerm2
				"\033]9;4;1;50\007", "\033]9;12\007", // ConEmu progress and others: no notification
				"\033]777;notify;Claude;Needs input; now\033\\", // body with ';', ST
				"\033]777;notify;OnlyTitle\007", //
				"\033]9;\u0001re\bd\u0085\u202e\007", // control and bidi characters dropped
				"\033]9;" + "x".repeat(1000) + "\007",
				// marks, zero-width and separator characters, a BOM; a cut that would split a surrogate pair
				"\033]9;a\u200eb\u200fc\u061cd\u200be\u200df\u2028g\u2029h\ufeffi\007",
				"\033]9;" + "y".repeat(VT100Emulator.MAX_NOTIFICATION - 2) + "\ud83d\ude00\ud83d\ude00\ud83d\ude00\007");
		assertAll(() -> assertTextEquals("AB"),
				() -> assertEquals(List.of("null|null", "null|Build done", "Claude|Needs input; now", "OnlyTitle|null",
						"null|red", "null|" + "x".repeat(VT100Emulator.MAX_NOTIFICATION - 1) + "\u2026",
						"null|abcdefghi",
						"null|" + "y".repeat(VT100Emulator.MAX_NOTIFICATION - 2) + "\ud83d\ude00\u2026"),
						control.getNotifications()),
				() -> assertEquals(List.of(), control.getAllTitles()));
	}

	@Test
	public void testPasteLineBreaks() {
		assertEquals(0, VT100TerminalControl.lineBreaks("ls -l"));
		assertEquals(1, VT100TerminalControl.lineBreaks("ls -l\n")); // runs it: asked
		assertEquals(1, VT100TerminalControl.lineBreaks("rm -rf x\r"));
		assertEquals(1, VT100TerminalControl.lineBreaks("cd /\r\nrm -rf x"));
		assertEquals(4, VT100TerminalControl.lineBreaks("a\rb\nc\n\n"));
	}

	@Test
	public void testPasteLineEndings() {
		// each line break goes as a CR, as the Enter key sends it: a Windows CR LF is one break
		assertEquals("a\rb\rc\rd", VT100TerminalControl.pasteText("a\r\nb\nc\rd", false));
		assertEquals("\033[200~a\rb\033[201~", VT100TerminalControl.pasteText("a\r\nb", true));
	}

	@Test
	public void testBracketedPasteCannotEndEarly() {
		String start = "\033[200~", end = "\033[201~";
		assertEquals(start + "a[201~b" + end, VT100TerminalControl.bracketed("a\033[201~b")); // ESC goes, the rest is text
		// a marker put together from the pieces left after taking one out
		assertEquals(start + "[20[201~1~x" + end, VT100TerminalControl.bracketed("\033[20\033[201~1~x"));
		assertEquals(start + "201~x" + end, VT100TerminalControl.bracketed("\u009b201~x")); // C1 CSI
		String inner = VT100TerminalControl.bracketed("\033[20\033[201~1~rm -rf x\r");
		assertEquals(inner.length() - end.length(), inner.indexOf(end)); // the only end marker is the last
	}


	@Test
	public void testHyperlinks() {
		run("a\033]8;id=1;https://example.com/x\033\\link\033]8;;\033\\b ", // ST
				"\033]8;;file://host/tmp/\ud55c\007\ud55c\033]8;;\007 ", // a wide character: both cells
				"\033]8;;javascript:alert(1)\007js\033]8;;\007");
		assertAll(() -> assertTextEquals("alinkb \ud55c  js"), // the filler cell reads as a space here
				() -> assertNull(data.getLink(0, 0)), //
				() -> assertEquals("https://example.com/x", data.getLink(0, 1)),
				() -> assertEquals("https://example.com/x", data.getLink(0, 4)), //
				() -> assertNull(data.getLink(0, 5)),
				() -> assertEquals("file://host/tmp/\ud55c", data.getLink(0, 7)),
				() -> assertEquals("file://host/tmp/\ud55c", data.getLink(0, 8)), //
				() -> assertNull(data.getLink(0, 10))); // not a scheme that is opened
		run("\rXY"); // written over: the link goes
		assertAll(() -> assertNull(data.getLink(0, 1)), () -> assertEquals("https://example.com/x", data.getLink(0, 2)));
	}

	@Test
	public void testHyperlinksBounded() {
		// a different link on every cell: the buffer holds at most MAX_LINKS of them, each once
		data.setMaxHeight(100);
		emulator.setDimensions(10, 40);
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < 1200; i++) {
			out.append("\033]8;;https://x/").append(i).append("\007z");
		}
		run(out.toString(), "\033]8;;\007");
		java.util.Set<String> held = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		for (int line = 0; line < data.getHeight(); line++) {
			for (int col = 0; col < data.getWidth(); col++) {
				if (data.getLink(line, col) != null) {
					held.add(data.getLink(line, col));
				}
			}
		}
		assertEquals(VT100EmulatorBackend.MAX_LINKS, held.size());
		assertNull(data.getLink(1100 / 40, 1100 % 40)); // past the limit while all are still on cells: no link
		// the same link again is the same string
		run("\033]8;;https://x/0\007ab\033]8;;\007");
		assertEquals(true, data.getLink(30, 0) == data.getLink(30, 1));
		// once the cells that had them are gone, new links are taken again (looked for twice a second)
		run("\r\n".repeat(200));
		try {
			Thread.sleep(600);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		run("\033]8;;https://new/\007n\033]8;;\007");
		assertEquals("https://new/", data.getLink(data.getCursorLine(), data.getCursorColumn() - 1));
	}

	@Test
	public void testClipboard() {
		String big = "\ud55c".repeat(200000); // 600 KB of UTF-8, past the limit of other OSCs
		String bigBase64 = Base64.getEncoder().encodeToString(big.getBytes(StandardCharsets.UTF_8));
		run("\033]52;c;" + Base64.getEncoder().encodeToString("hi \ud55c\uae00\n".getBytes(StandardCharsets.UTF_8)) + "\007",
				"\033]52;c;?\007", // a read: never answered
				"\033]52;;aGk=\033\\", // no target, ST
				"\033]52;c;!!!\007", "\033]52;c;\007", // not base64, empty
				"\033]52;c;" + bigBase64 + "\007", //
				"\033]52;c;" + "A".repeat(VT100Emulator.MAX_CLIPBOARD_OSC + 4) + "\007", // too long
				"OK");
		assertAll(() -> assertTextEquals("OK"),
				() -> assertEquals(List.of("hi \ud55c\uae00\n", "hi", big), control.getClipboard()));
	}

	@Test
	public void testUnsupportedStringsAreNotShown() {
		// DCS (an XTGETTCAP query), SOS, PM and APC, each up to its ST
		run("a\033P+q544e\033\\b\033Xsos\033\\c\033^pm\033\\d\033_apc\033\\e");
		assertTextEquals("abcde");
		// an ESC inside the string that is not an ST starts a new sequence
		run("\033Pdcs\033[2Cf");
		assertTextEquals("abcde  f");
	}

	@Test
	public void testUnsupportedEscapesAreNotShown() {
		// ESC # 6 (double width line), ESC SP F (7-bit controls) and ESC % G (UTF-8)
		// have intermediate bytes
		run("\033#6a\033 Fb\033%Gc");
		assertTextEquals("abc");
	}

	@Test
	public void testUnsupportedControlSequencesAreNotShownOrRun() {
		// intermediate bytes: CSI 2 SP q (cursor style), and CSI 1 SP @ (shift left) is not ICH
		run("ab", "\033[2 q", "\033[1;1H", "\033[1 @");
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals("ab"));
		// private markers other than '?' are not DEC private modes: CSI = 1049 h
		run("\033[>4;1m\033[=1049hc");
		assertTextEquals("cb");
	}

	@Test
	public void testControlCharactersRunInsideASequence() {
		// as vttest checks: the BS runs, then CSI 2 C goes on
		run("ABCD\r", "\033[2\bC", "x");
		assertTextEquals("ABxD");
		// a CR and a LF inside, then CSI 1 A
		run("\033[1\r\nAy");
		assertAll(() -> assertTextEquals("yBxD"), () -> assertCursorLocation(0, 1));
		// ESC inside a sequence starts a new one
		run("\033[3\033[2Cz");
		assertTextEquals("yBxz");
	}

	@Test
	public void testCancelAndSubstituteEndASequence() {
		// CSI 12 CAN X: the X is a character, not ECH
		run("ab\r\033[12\u0018X");
		assertTextEquals("Xb");
		run("\033]0;never\u001aY");
		assertAll(() -> assertTextEquals("XY"), () -> assertEquals(List.of(), control.getAllTitles()));
	}

	@Test
	public void testOtherControlCharactersAreNotShown() {
		// SO, SI, ENQ and DEL are not characters on the screen; VT and FF move down as LF
		run("a\u000eb\u000fc\u0005d\u007fe\u000bf\u000cg");
		assertTextEquals("abcde", "     f", "      g");
	}

	@Test
	public void testWidthCountedWholeOrAsShellsCount() {
		// a family (three emoji joined by ZWJ) and a heart made wide by VS16
		String family = "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67", heart = "\u2764\ufe0f";
		// by default a cluster is counted whole: 2 + 2
		run(family + heart);
		assertCursorLocation(0, 4);
		// legacy: code point by code point, as wcwidth and the shells: 2 + 0 + 2 + 0 + 2 and 1 + 0
		emulator.setLegacyWidth(true);
		run("\r\n" + family + heart);
		assertAll(() -> assertCursorLocation(1, 7), () -> assertEquals(1, data.getCellWidth(1, 6)));
		// mode 2027: the program counts whole, whatever the preference; DECRQM reports it
		run("\033[?2027$p\033[?2027h\033[?2027$p\r\n" + family + heart);
		assertAll(() -> assertCursorLocation(2, 4),
				() -> assertEquals("\033[?2027;2$y\033[?2027;1$y", control.takeOutput()));
		// reset, and a full reset, give the preference back
		run("\033[?2027l\r\n" + heart + "\033[?2027h\033c" + heart);
		assertAll(() -> assertCursorLocation(0, 1), () -> assertEquals(1, data.getCellWidth(0, 0)));
	}

	@Test
	public void testDeviceAttributes() {
		// DA1: a VT100 with advanced video, as xterm in VT100 mode; DA2: type 0, version 0
		run("\033[c\033[0c\033[>c\033[>0c\033[1c");
		assertEquals("\033[?1;2c\033[?1;2c\033[>0;0;0c\033[>0;0;0c", control.takeOutput());
	}

	@Test
	public void testZeroParameterMeansOne() {
		// ECMA-48: a count or a position of 0 is the same as leaving it out
		run("abcdef\r\033[0C\033[0P");
		assertAll(() -> assertTextEquals("acdef"), () -> assertCursorLocation(0, 1));
		run("\033[0@");
		assertTextEquals("a cdef");
		run("\033[0C\033[0X");
		assertTextEquals("a  def");
		run("\033[3;0H\033[0A");
		assertCursorLocation(1, 0);
		run("\033[0;0H");
		assertCursorLocation(0, 0);
	}

	@Test
	public void testIndexAndNextLine() {
		// IND goes down a line in the same column, NEL to the start of the next one
		run("A\033DB\033EC");
		assertTextEquals("A", " B", "C");
	}

	@Test
	public void testTabStops() {
		// one every 8 columns to begin with
		run("\t1");
		// TBC 3 clears them all, HTS sets one at column 21
		run("\033[3g\033[1;21H\033H\r\t2");
		// CBT goes back to it, CHT past the last stop goes to the right margin
		run("\033[Z3\033[1;1H\033[2I4");
		assertTextEquals(" ".repeat(8) + "1" + " ".repeat(11) + "3" + " ".repeat(58) + "4");
		// TBC 0 clears the stop at the cursor only, so a tab goes to the right margin
		run("\033[1;21H\033[0g\r\t5");
		assertTextEquals(" ".repeat(8) + "1" + " ".repeat(11) + "3" + " ".repeat(58) + "5");
	}

	@Test
	public void testRepeatPrecedingCharacter() {
		run("A\033[3b");
		assertTextEquals("AAAA");
		// after a control there is no preceding character to repeat
		run("\r\n\033[3bx\033[0b");
		assertTextEquals("AAAA", "xx");
	}

	@Test
	public void testHvpAndScoSaveRestore() {
		run("\033[3;4fF");
		assertCursorLocation(2, 4);
		run("\033[2;2H\033[s\033[10;10H\033[uS");
		assertAll(() -> assertTextEquals("", " S", "   F"), () -> assertCursorLocation(1, 2));
	}

	@Test
	public void testScreenAlignmentTest() {
		data.setMaxHeight(1000);
		run("\033[5;10r\033[3;3H\033#8");
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < WINDOW_LINES; i++) {
			expected.add("E".repeat(WINDOW_COLUMNS));
		}
		assertAll(() -> assertTextEquals(expected), () -> assertCursorLocation(0, 0));
		// the margins are reset: a line feed at the bottom scrolls the whole screen
		run(CURSOR_POSITION(WINDOW_LINES, 1) + "\nx");
		expected.add("x");
		assertTextEquals(expected);
	}

	@Test
	public void testAutoWrapOff() {
		// DECAWM off: what goes past the right margin replaces the last character
		run("\033[?7l", "x".repeat(WINDOW_COLUMNS + 5), "Y");
		assertAll(() -> assertTextEquals("x".repeat(WINDOW_COLUMNS - 1) + "Y"),
				() -> assertCursorLocation(0, WINDOW_COLUMNS - 1));
		// on again, the next character wraps
		run("\033[?7hZz");
		assertTextEquals("x".repeat(WINDOW_COLUMNS - 1) + "Z", "z");
	}

	@Test
	public void testOriginMode() {
		// DECOM: positions count from the top margin and stay inside the region
		run("\033[10;12r\033[?6h");
		assertCursorLocation(9, 0);
		run("\033[1;1HO\033[5;1HP\033[6n");
		assertAll(() -> assertCursorLocation(11, 1), () -> assertEquals("\033[3;2R", control.takeOutput()));
		// off, the cursor goes to the top of the screen
		run("\033[?6l");
		assertCursorLocation(0, 0);
		run("\033[r");
		List<String> expected = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			expected.add(i == 9 ? "O" : i == 11 ? "P" : "");
		}
		assertTextEquals(expected);
	}

	@Test
	public void testLineDrawing() {
		// ESC ( 0 puts DEC's special graphics in G0, ESC ( B ASCII again
		run("\033(0lqk\033(B x");
		assertTextEquals("┌─┐ x");
		// SO and SI switch between G1 and G0
		run("\033)0\u000eq\u000fq");
		assertTextEquals("┌─┐ x─q");
		// a full reset puts ASCII back
		run("\033(0\033c\033[3Jq");
		assertTextEquals("q");
	}

	@Test
	public void testSavedRenditionIsPerScreen() {
		// ESC 7 saves the rendition with the cursor, one slot per screen as the cursor
		run("\033[31mR\0337\033[0m");
		run(ALTERNATE_SCREEN_ON + "\033[32mG\0337\033[0m\0338g");
		int alternate = data.getHeight() - WINDOW_LINES;
		assertEquals(data.getStyle(alternate, 0), data.getStyle(alternate, 1));
		// back on the normal screen, its own slot: red, not the alternate screen's green
		run(ALTERNATE_SCREEN_OFF + "\033[0m\0338r");
		int normal = data.getHeight() - WINDOW_LINES;
		assertAll(() -> assertTextEquals("Rr"),
				() -> assertEquals(data.getStyle(normal, 0), data.getStyle(normal, 1)));
	}

	@Test
	public void testFullResetForgetsTheSavedRenditionAndCharacterSet() {
		run("\033[31m\033(0\0337\033c\0338q\033[0mz");
		int line = data.getHeight() - WINDOW_LINES;
		assertAll(() -> assertTextEquals("qz"), () -> assertEquals(data.getStyle(line, 1), data.getStyle(line, 0)));
	}

	@Test
	public void testNewCursorMovesForgetAPendingWrap() {
		emulator.setVT100LineWrapping(true);
		// each fills the first line, leaving a wrap pending, then moves: the next
		// character goes where the move put it and the line is not marked wrapped
		String full = "\033[1;1H" + "w".repeat(WINDOW_COLUMNS);
		run(full, "\033[3dv"); // VPA
		run(full, "\033[4;80fh"); // HVP
		run(full, "\033[5;10r\033[r", "s"); // DECSTBM, the cursor home
		String blank = " ".repeat(WINDOW_COLUMNS - 1);
		assertAll(() -> assertTextEquals("s" + "w".repeat(WINDOW_COLUMNS - 1), "", blank + "v", blank + "h"),
				() -> assertFalse(data.isWrappedLine(0)));
	}

	@Test
	public void testScreenAlignmentIgnoresTheBackground() {
		// DECALN writes in the default rendition, not in the current background
		run("\033[42m\033#8");
		assertAll(() -> assertNull(data.getStyle(0, 0)),
				() -> assertNull(data.getStyle(WINDOW_LINES - 1, WINDOW_COLUMNS - 1)));
	}

	@Test
	public void testWideCharactersWithAutoWrapOffAndRepeat() {
		// with auto wrap off a wide character at the margin takes the last two cells
		run("\033[?7l", "x".repeat(WINDOW_COLUMNS - 1), "한");
		assertTextEquals("x".repeat(WINDOW_COLUMNS - 2) + "한");
		// REP repeats a whole wide character, and a whole surrogate pair
		run("\033[?7h\033[2;1H한\033[2b\r\n😀\033[1b");
		assertTextEquals("x".repeat(WINDOW_COLUMNS - 2) + "한", "한 한 한", "😀😀");
	}

	@Test
	public void testLineDrawingTakesOneCell() {
		run("\033(0lqk\033(B");
		assertCursorLocation(0, 3);
	}

	@Test
	public void testLineCountsPastTheRegionStayInIt() {
		// IL, DL, SU and SD with a count past the scroll region empty the region and
		// leave the lines outside it alone, as in xterm
		for (String command : List.of("\033[30L", "\033[30M", "\033[30S", "\033[30T", "\033[23L\033[23M")) {
			List<String> expected = new ArrayList<>();
			StringBuilder numbered = new StringBuilder("\033[r");
			for (int i = 1; i <= WINDOW_LINES; i++) {
				numbered.append(CURSOR_POSITION(i, 1)).append(i);
				expected.add(i == 1 || i == WINDOW_LINES ? String.valueOf(i) : "");
			}
			run(numbered.toString(), SCROLL_REGION(2, WINDOW_LINES - 1), CURSOR_POSITION(2, 1), command);
			assertTextEquals(expected);
		}
	}

	@Test
	public void testCursorMovesStopAtTheMargins() {
		run(SCROLL_REGION(5, 10));
		// from inside the region CUD, CUU, CNL and CPL stop at its margins
		run(CURSOR_POSITION(7, 3), "\033[20B");
		assertCursorLocation(9, 2);
		run("\033[20A");
		assertCursorLocation(4, 2);
		run("\033[20E");
		assertCursorLocation(9, 0);
		run("\033[20F");
		assertCursorLocation(4, 0);
		// from outside it they stop at the screen's edges only
		run(CURSOR_POSITION(12, 1), "\033[20B");
		assertCursorLocation(WINDOW_LINES - 1, 0);
		run(CURSOR_POSITION(3, 1), "\033[20A");
		assertCursorLocation(0, 0);
	}

	@Test
	public void testAlternateScreenKeepsTheNormalScreensModes() {
		// 1049 saves and restores as DECSC: line drawing and origin mode set on the
		// alternate screen do not stay on the normal one
		run(ALTERNATE_SCREEN_ON, "\033(0\033[?6h", ALTERNATE_SCREEN_OFF, "\033[1;1Hq");
		assertAll(() -> assertTextEquals("q"), () -> assertCursorLocation(0, 1));
	}

	@Test
	public void testLongerCharsetNamesAreNotLineDrawing() {
		// ESC ( % 5 and ESC ( " 4 designate sets with longer names: G0 is no longer line drawing
		run("\033(0q\033(%5q\033(0q\033(\"4q");
		assertTextEquals("\u2500q\u2500q");
	}

	@Test
	public void testOnlyEscHash8IsScreenAlignment() {
		run("ab\033# 8c");
		assertTextEquals("abc");
	}

	@Test
	public void testFullResetForgetsTheSavedCursor() {
		emulator.setVT100LineWrapping(true);
		// a full row leaves a wrap pending; ESC 8 after a reset must not bring it back
		run("w".repeat(WINDOW_COLUMNS), "\0337\033c\0338x");
		assertAll(() -> assertTextEquals("x"), () -> assertCursorLocation(0, 1));
	}

	@Test
	public void testRepeatPastAScreenful() {
		data.setMaxHeight(1000);
		// 1 + 1921 A's: 24 full rows and 2 more, the cursor after them
		run("A\033[1921b");
		assertAll(() -> assertEquals(2, data.getCursorColumn()),
				() -> assertEquals('A', data.getChar(data.getCursorLine(), 1)));
		// a count past 65535 is 65535, as in xterm: 1 + 65535 A's end 16 into a line
		long start = System.nanoTime();
		run("\033[2J\033[HA\033[99999b");
		assertAll(() -> assertEquals(16, data.getCursorColumn()),
				() -> assertTrue(System.nanoTime() - start < 5_000_000_000L));
	}

	@Test
	public void testRepeatAWideCharacterPastAScreenfulOnAnOddWidth() {
		emulator.setVT100LineWrapping(true);
		emulator.setDimensions(5, 5);
		// two per line, the last column left empty: 31 of them end one into the 16th line
		run("\u4e2d\033[30b");
		assertAll(() -> assertEquals(2, data.getCursorColumn()),
				() -> assertEquals('\u4e2d', data.getChar(data.getCursorLine(), 0)),
				() -> assertEquals('\u4e2d', data.getChar(data.getCursorLine() - 1, 2)));
	}

	@Test
	public void testNinetySixCharacterSetReplacesG1() {
		// ESC - designates into G1: the line drawing set before it is gone
		run("\033)0\033-A\016q\017");
		assertTextEquals("q");
	}

	@Test
	public void testSavedCursorSurvivesTheAlternateScreen() {
		// what ESC 7 saved on the normal screen is still there after a 1049 round trip
		run("\033(0\033[3;4H\0337\033(B\033[H", ALTERNATE_SCREEN_ON, "\033(B\033[5;5H\0337", ALTERNATE_SCREEN_OFF,
				"\0338q");
		assertAll(() -> assertEquals('\u2500', data.getChar(2, 3)), () -> assertCursorLocation(2, 4));
	}

	@Test
	public void testTabStopsPastANarrowedScreen() {
		emulator.setVT100LineWrapping(true);
		run("\t\r"); // the stops are set on 80 columns
		emulator.setDimensions(WINDOW_LINES, 10);
		// at the margin with a wrap pending, a TAB to a stop past it stays put and keeps
		// the wrap: the next character goes on the next line
		run("\033[1;1H" + "x".repeat(10), "\ty");
		assertAll(() -> assertEquals(1, data.getCursorColumn()),
				() -> assertEquals('y', data.getChar(data.getCursorLine(), 0)));
		run("\033[1;1H" + "x".repeat(10), "\033[2Iz");
		assertEquals('z', data.getChar(data.getCursorLine(), 0));
	}

	@Test
	public void testLineEditsTabsAndSavedCursorAsInXterm() {
		emulator.setVT100LineWrapping(true);
		// IL and DL put the cursor on the left margin
		run(CURSOR_POSITION(2, 5), "\033[Lx");
		assertCursorLocation(1, 1);
		run(CURSOR_POSITION(2, 5), "\033[My");
		assertCursorLocation(1, 1);
		// a TAB with no stop ahead keeps a pending wrap, and restoring the cursor puts one back
		String full = CURSOR_POSITION(4, 1) + "t".repeat(WINDOW_COLUMNS);
		run(full, "\ta");
		assertCursorLocation(4, 1);
		run(full, "\0337", CURSOR_POSITION(1, 1), "\0338", "b");
		assertCursorLocation(4, 1);
		// but with auto wrap off the next character takes the last column
		run(full, "\0337\033[?7l\0338", "c\033[?7h");
		assertAll(() -> assertCursorLocation(3, WINDOW_COLUMNS - 1),
				() -> assertEquals('c', data.getChar(3, WINDOW_COLUMNS - 1)));
		// in origin mode a saved cursor comes back inside the region
		run("\033[r\033[?6h", CURSOR_POSITION(20, 1), "\0337\033[5;10r\0338");
		assertCursorLocation(9, 0);
		run("\033[?6l\033[r");
		// DECSTBM: a margin left out is the edge of the screen; a region of one line or none is ignored
		run(CURSOR_POSITION(10, 10), "\033[9;3r");
		assertCursorLocation(9, 9);
		run(CURSOR_POSITION(8, 1), "above", CURSOR_POSITION(9, 1), "top", "\033[9r", CURSOR_POSITION(9, 1), SCROLL_REVERSE);
		assertAll(() -> assertEquals('a', data.getChar(7, 0)), () -> assertEquals('\000', data.getChar(8, 0)),
				() -> assertEquals('t', data.getChar(9, 0)));
	}

	@Test
	public void testAlternateScreen() {
		data.setMaxHeight(1000);
		run("Hello 1\r\nHello 2");
		assertAll(() -> assertCursorLocation(1, 7), () -> assertTextEquals("Hello 1", "Hello 2"));
		// a full screen program takes the screen: it starts blank and no history is kept
		run(ALTERNATE_SCREEN_ON);
		assertAll(() -> assertCursorLocation(0, 0), () -> assertTextEquals(""));
		assertEquals(WINDOW_LINES, data.getHeight());
		run("Full screen");
		assertTextEquals("Full screen");
		run(ALTERNATE_SCREEN_ON); // programs do ask twice
		assertTextEquals("Full screen");
		// and gives it back with what was there before, cursor included
		run(ALTERNATE_SCREEN_OFF);
		assertAll(() -> assertCursorLocation(1, 7), () -> assertTextEquals("Hello 1", "Hello 2"));
		run(ALTERNATE_SCREEN_OFF); // harmless twice as well
		assertAll(() -> assertCursorLocation(1, 7), () -> assertTextEquals("Hello 1", "Hello 2"));
	}

	@Test
	public void testDecPrivateModes() {
		// the cursor hidden and shown again by a program
		run("\u001b[?25l");
		assertFalse(control.isCursorShown());
		run("\u001b[?25h");
		assertTrue(control.isCursorShown());
		// several modes in one sequence, as ncurses sends them: every one of them counts
		run("\u001b[?2004;25l");
		assertAll(() -> assertFalse(control.isCursorShown()), () -> assertFalse(control.isBracketedPaste()));
		run("\u001b[?25;2004h");
		assertAll(() -> assertTrue(control.isCursorShown()), () -> assertTrue(control.isBracketedPaste()));
	}

	@Test
	public void testMouseModes() {
		// how ncurses turns the mouse on: both modes in one sequence
		run("\u001b[?1006;1000h");
		assertAll(() -> assertEquals(1000, control.getMouseMode()), () -> assertTrue(control.isSgrMouseEncoding()));
		run("\u001b[?1002h");
		assertEquals(1002, control.getMouseMode());
		run("\u001b[?1000;1006l");
		assertAll(() -> assertEquals(0, control.getMouseMode()), () -> assertFalse(control.isSgrMouseEncoding()));
		run("\u001b[?1004h");
		assertTrue(control.isFocusReporting());
		run("\u001b[?1004l");
		assertFalse(control.isFocusReporting());
	}

	@Test
	public void testFaint() {
		// SGR 2 makes the text faint; 22 takes both bold and faint off, as in xterm
		run("\u001b[2mfaint\u001b[22m normal \u001b[1;2mboth\u001b[22mplain");
		assertTrue(data.getStyle(0, 0).isDim());
		assertFalse(data.getStyle(0, 0).isBold());
		assertFalse(data.getStyle(0, 6).isDim());
		assertTrue(data.getStyle(0, 13).isDim());
		assertTrue(data.getStyle(0, 13).isBold());
		assertFalse(data.getStyle(0, 17).isDim());
		assertFalse(data.getStyle(0, 17).isBold());		// 21 is double underline in ECMA-48, not normal intensity: it takes bold off as before, faint stays
		run("\r\n\u001b[1;2ma\u001b[21mb");
		assertTrue(data.getStyle(1, 1).isDim());
		assertFalse(data.getStyle(1, 1).isBold());
	}

	@Test
	public void testModifiedSpecialKeys() {
		// xterm's spelling: CSI number ; modifier final, with 2 shift, 3 alt, 5 control and their sums
		Map<Integer, String> keys = Map.ofEntries(Map.entry(SWT.ARROW_UP, "1;%dA"), Map.entry(SWT.ARROW_DOWN, "1;%dB"),
				Map.entry(SWT.ARROW_RIGHT, "1;%dC"), Map.entry(SWT.ARROW_LEFT, "1;%dD"), Map.entry(SWT.HOME, "1;%dH"),
				Map.entry(SWT.END, "1;%dF"), Map.entry(SWT.INSERT, "2;%d~"), Map.entry((int) SWT.DEL, "3;%d~"), Map.entry(SWT.PAGE_UP, "5;%d~"),
				Map.entry(SWT.PAGE_DOWN, "6;%d~"), Map.entry(SWT.F1, "1;%dP"), Map.entry(SWT.F2, "1;%dQ"),
				Map.entry(SWT.F3, "1;%dR"), Map.entry(SWT.F4, "1;%dS"), Map.entry(SWT.F5, "15;%d~"),
				Map.entry(SWT.F6, "17;%d~"), Map.entry(SWT.F7, "18;%d~"), Map.entry(SWT.F8, "19;%d~"),
				Map.entry(SWT.F9, "20;%d~"), Map.entry(SWT.F10, "21;%d~"), Map.entry(SWT.F11, "23;%d~"),
				Map.entry(SWT.F12, "24;%d~"));
		Map<Integer, Integer> modifiers = Map.of(SWT.SHIFT, 2, SWT.ALT, 3, SWT.CTRL, 5, SWT.CTRL | SWT.SHIFT, 6,
				SWT.CTRL | SWT.ALT | SWT.SHIFT, 8);
		keys.forEach((key, spelling) -> modifiers.forEach((mask, modifier) -> assertEquals(
				"\u001b[" + spelling.formatted(modifier), VT100TerminalControl.modifiedSpecialKey(key, mask))));
		// no modifier held that xterm can spell, or a key it does not spell this way: not this way
		assertEquals(null, VT100TerminalControl.modifiedSpecialKey(SWT.ARROW_UP, 0));
		assertEquals(null, VT100TerminalControl.modifiedSpecialKey(SWT.TAB, SWT.CTRL));
		// the Mac's Cmd, alone or with others, stays in Eclipse: Cmd+Shift+Left is not Shift+Left
		assertEquals(null, VT100TerminalControl.modifiedSpecialKey(SWT.ARROW_LEFT, SWT.COMMAND));
		assertEquals(null, VT100TerminalControl.modifiedSpecialKey(SWT.ARROW_LEFT, SWT.COMMAND | SWT.SHIFT));
	}

	@Test
	public void testCtrlCharacter() {
		// xterm: Ctrl+2 to Ctrl+8 are NUL, ESC, FS, GS, RS, US and DEL
		assertEquals("\u0000\u001b\u001c\u001d\u001e\u001f\u007f",
				"2345678".chars().map(c -> VT100TerminalControl.ctrlCharacter((char) c))
						.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString());
		assertEquals('\u0000', VT100TerminalControl.ctrlCharacter(' '));
		assertEquals('\u001f', VT100TerminalControl.ctrlCharacter('/'));
		assertEquals('1', VT100TerminalControl.ctrlCharacter('1'));
		assertEquals('\u0016', VT100TerminalControl.ctrlCharacter('\u0016'));
	}

	@Test
	public void testAltSendsEscape() {
		assertTrue(VT100TerminalControl.altSendsEscape(SWT.ALT, 'f', 'f'));
		assertTrue(VT100TerminalControl.altSendsEscape(SWT.ALT | SWT.SHIFT, 'f', 'F'));
		// a real Ctrl+Alt+V gives a control character and keeps its Alt
		assertTrue(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, 'v', '\u0016'));
		// AltGr+Q on a German keyboard: Ctrl+Alt with the '@' it types, no ESC
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, 'q', '@'));
		// AltGr still held on Backspace or Enter: their control character alone, as before
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, SWT.BS, '\b'));
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, SWT.CR, '\r'));
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL, 'v', '\u0016'));
		assertFalse(VT100TerminalControl.altSendsEscape(0, 'f', 'f'));
		// Ctrl+Alt+V on a Russian keyboard, whose key code is the layout's own letter
		assertTrue(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, '\u043c', '\u0016'));
		// a dead key with AltGr has no character, a special key no letter
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, ']', '\u0000'));
		assertFalse(VT100TerminalControl.altSendsEscape(SWT.CTRL | SWT.ALT, SWT.KEYPAD_CR, '\r'));
	}

	@Test
	public void testKeyModifiers() {
		// Delete with AltGr still held, which SWT reports as Ctrl+Alt, is a plain Delete
		assertEquals(0, VT100TerminalControl.keyModifiers(SWT.CTRL | SWT.ALT, SWT.DEL));
		assertEquals(SWT.SHIFT, VT100TerminalControl.keyModifiers(SWT.CTRL | SWT.ALT | SWT.SHIFT, SWT.DEL));
		assertEquals(SWT.CTRL, VT100TerminalControl.keyModifiers(SWT.CTRL | SWT.BUTTON1, SWT.DEL));
		assertEquals(SWT.ALT, VT100TerminalControl.keyModifiers(SWT.ALT, SWT.DEL));
		assertEquals(SWT.CTRL | SWT.ALT, VT100TerminalControl.keyModifiers(SWT.CTRL | SWT.ALT, SWT.ARROW_UP));
	}

	@Test
	public void testAlternateScreenIsReported() {
		assertFalse(emulator.isAlternateScreen());
		run("\u001b[?1049h");
		assertTrue(emulator.isAlternateScreen());
		run("\u001b[?1049l");
		assertFalse(emulator.isAlternateScreen());
	}

	@Test
	public void testResetStateLeavesAlternateScreen() {
		data.setMaxHeight(1000);
		run("Hello 1\r\nHello 2");
		run(ALTERNATE_SCREEN_ON);
		run("Full screen");
		// the connection ends while the program has the screen; the next one starts
		// on the normal screen, with its history back
		emulator.resetState();
		assertAll(() -> assertTextEquals("Hello 1", "Hello 2"), () -> assertEquals(1000, data.getMaxHeight()));
		// a late request to leave does not bring back the old program's screen
		run(ALTERNATE_SCREEN_OFF);
		assertTextEquals("Hello 1", "Hello 2");
		for (int i = 0; i < WINDOW_LINES; i++) {
			run("\r\nmore");
		}
		assertEquals(WINDOW_LINES + 2, data.getHeight()); // history accumulates again
	}

	@Test
	public void testRepeatedAlternateScreenOffKeepsMargins() {
		run("A\r\nB\r\nC");
		run(SCROLL_REGION(1, 2));
		run(ALTERNATE_SCREEN_OFF); // already on the normal screen: must change nothing
		run(CURSOR_POSITION(2, 1), "\n");
		// the newline on the bottom margin scrolls rows 1 and 2 only
		assertTextEquals("B", "", "C");
	}

	@Test
	public void testBufferLineLimitWhileAlternateScreen() {
		data.setMaxHeight(1000);
		emulator.setBufferLineLimit(300);
		assertEquals(300, data.getMaxHeight());
		run(ALTERNATE_SCREEN_ON);
		// a preference change must not give the alternate screen a history
		emulator.setBufferLineLimit(500);
		assertEquals(WINDOW_LINES, data.getMaxHeight());
		for (int i = 0; i < 2 * WINDOW_LINES; i++) {
			run("line\r\n");
		}
		assertEquals(WINDOW_LINES, data.getHeight());
		// and the new limit is the normal screen's once it is back
		run(ALTERNATE_SCREEN_OFF);
		assertEquals(500, data.getMaxHeight());
	}

	/**
	 * Both resets, ESC c and the one before a connection, forget everything a program
	 * set: with every DEC private mode (1 to 9999) and ANSI mode set, then with every
	 * one reset, and the other state a program can change, a reset emulator must look
	 * and act as a new one. A mode added later is covered without touching this test.
	 */
	@Test
	public void testResetsForgetEverythingAProgramSet() {
		List<Object> fresh = probe();
		for (char mode : new char[] { 'h', 'l' }) {
			for (String reset : new String[] { "ESC c", "resetState" }) {
				before();
				StringBuilder set = new StringBuilder();
				for (int n = 1; n < 10000; n++) {
					set.append("\u001b[?").append(n).append(mode);
				}
				for (int n = 1; n < 100; n++) {
					set.append("\u001b[").append(n).append(mode);
				}
				set.append("\u001b[5;10r\u001b[1;31;4m\u001b(0\u001b)0\u000e\u001b]8;;https://example.com/\u0007");
				set.append("\u001b[3g\u001b[1;5H\u001bH\u001b[2;3H\u001b7\u001b[1;9Hq");
				run(set.toString());
				if (reset.equals("ESC c")) {
					run("\u001bc");
				} else {
					emulator.resetState();
				}
				assertEquals(fresh, probe(), "CSI ? n " + mode + ", then " + reset);
			}
		}
	}

	/** What the emulator shows and tells the control after some text: its state, as far as it shows */
	private List<Object> probe() {
		run("\u001b[2J\u001b[H\u001b[3b", "aq\u4e2d\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67\tb",
				"\u001b[1;" + (WINDOW_COLUMNS - 1) + "Hxyz", "\u001b[3;1Hcd\u001b[3;1He",
				"\u001b[" + WINDOW_LINES + ";1H\n\n", "\u001b8s");
		List<Object> state = new ArrayList<>();
		for (int line = 0; line < data.getHeight(); line++) {
			state.add(line + ": " + new String(data.getChars(line) == null ? new char[0] : data.getChars(line)));
			for (int column = 0; column < data.getWidth(); column++) {
				state.add(data.getStyle(line, column));
				state.add(data.getLink(line, column));
			}
		}
		state.add("cursor " + data.getCursorLine() + "," + data.getCursorColumn());
		for (java.lang.reflect.Method getter : MockTerminalControlForText.class.getDeclaredMethods()) {
			Class<?> type = getter.getReturnType();
			if (getter.getParameterCount() == 0 && (type == boolean.class || type == int.class)) {
				try {
					state.add(getter.getName() + " " + getter.invoke(control));
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			}
		}
		return state;
	}

	@Test
	public void testResetStateEndsDecPrivateModes() {
		run("\u001b[?25l\u001b[?2004h\u001b[?1h\u001b]8;;https://example.com/\u0007");
		assertAll(() -> assertFalse(control.isCursorShown()), () -> assertTrue(control.isBracketedPaste()),
				() -> assertTrue(control.isApplicationCursorKeys()));
		// the connection ends while the program has them set, a link open too; the next one starts clean
		emulator.resetState();
		run("x");
		assertAll(() -> assertTrue(control.isCursorShown()), () -> assertFalse(control.isBracketedPaste()),
				() -> assertFalse(control.isApplicationCursorKeys()),
				() -> assertNull(data.getLink(data.getCursorLine(), data.getCursorColumn() - 1)));
	}

	@Test
	public void testEmptyDecPrivateModeNamesNoMode() {
		// CSI ? 2004 ; h: the empty parameter is no mode, not 1 (application cursor keys)
		run("\u001b[?2004;h");
		assertAll(() -> assertTrue(control.isBracketedPaste()), () -> assertFalse(control.isApplicationCursorKeys()));
	}

	@Test
	public void testModesPastTheSixteenthAreDropped() {
		// 17 modes: the first 16 are taken, the 17th is dropped, and the sequence does not
		// stop the text after it
		run("\u001b[?25l\u001b[?" + "2004;".repeat(16) + "25hx");
		assertAll(() -> assertTrue(control.isBracketedPaste()), () -> assertFalse(control.isCursorShown()));
		run("\u001b[?25h\u001b[?" + "2004;".repeat(16) + "25ly");
		assertAll(() -> assertFalse(control.isBracketedPaste()), () -> assertTrue(control.isCursorShown()),
				() -> assertTextEquals("xy"));
	}

	@Test
	public void testFullResetEndsDecPrivateModes() {
		run("\u001b[?25l\u001b[?2004h");
		// ESC c (RIS) resets every mode a program set, as a new connection does
		run("\u001bc");
		assertAll(() -> assertTrue(control.isCursorShown()), () -> assertFalse(control.isBracketedPaste()));
	}

	@Test
	public void testResetStateEndsMouseModes() {
		run("\u001b[?1002;1006;1004h\u001b[?2026h");
		assertAll(() -> assertEquals(1002, control.getMouseMode()), () -> assertTrue(control.isSgrMouseEncoding()),
				() -> assertTrue(control.isFocusReporting()), () -> assertTrue(control.isSynchronizedOutput()));
		// a program cut off while listening to the mouse, or in the middle of a
		// synchronized update, must not leave the next connection with it
		emulator.resetState();
		assertAll(() -> assertEquals(0, control.getMouseMode()), () -> assertFalse(control.isSgrMouseEncoding()),
				() -> assertFalse(control.isFocusReporting()), () -> assertFalse(control.isSynchronizedOutput()));
	}

	@Test
	public void testFullResetLeavesAlternateScreen() {
		data.setMaxHeight(1000);
		run("Hello 1\r\nHello 2");
		run(ALTERNATE_SCREEN_ON);
		run("Full screen");
		run("\u001bc"); // ESC c, a full reset
		assertEquals(1000, data.getMaxHeight());
		// a late request to leave does not bring back the screen from before the reset
		run("after");
		run(ALTERNATE_SCREEN_OFF);
		// the normal screen with its history (CSI 2 J keeps what was on it), never the program's
		StringBuilder all = new StringBuilder();
		for (int line = 0; line < data.getHeight(); line++) {
			char[] chars = data.getChars(line);
			all.append(chars == null ? "" : new String(chars).replace("\000", "").trim()).append('\n');
		}
		assertTrue(all.toString().contains("Hello 2"));
		assertTrue(!all.toString().contains("Full screen"));
		assertTrue(all.toString().trim().endsWith("after"));
	}

	@Test
	public void testFullResetErasesInTheDefaultBackground() {
		run("\u001b[42m", "\u001bc", "x");
		// the screen a program left green comes back in the default background
		int line = data.getHeight() - WINDOW_LINES;
		TerminalStyle erased = data.getStyle(line, 1);
		assertTrue(erased == null
				|| erased.getBackgroundTerminalColor() == data.getStyle(line, 0).getBackgroundTerminalColor());
	}

	@Test
	public void testResetStateResetsTheStyleAfterTheAlternateScreen() {
		run("\u001b[31m");
		run(ALTERNATE_SCREEN_ON);
		emulator.resetState();
		// leaving the alternate screen puts back the red; the reset after it still resets
		run("x\u001b[0my");
		int line = data.getHeight() - WINDOW_LINES;
		assertEquals(data.getStyle(line, 1), data.getStyle(line, 0));
	}

	@Test
	public void testAlternateScreenModesAndTheCursor() {
		data.setMaxHeight(1000);
		run("Hello 1\r\nHello 2");
		// 47 and 1047 move no cursor, neither in nor out: it stays where it is
		run(CURSOR_POSITION(5, 3), "\u001b[?1047h");
		assertCursorLocation(4, 2);
		run("x", "\u001b[?1047l");
		assertAll(() -> assertCursorLocation(4, 3), () -> assertTextEquals("Hello 1", "Hello 2"));
		run(CURSOR_POSITION(2, 8));
		// 1049 brings it back to where it was on the way in
		run(ALTERNATE_SCREEN_ON, CURSOR_POSITION(5, 3), "x", ALTERNATE_SCREEN_OFF);
		assertCursorLocation(1, 7);
		// ESC 7 / ESC 8 keep a slot per screen: the program's does not overwrite the shell's
		run(CURSOR_POSITION(1, 2), "\u001b7", ALTERNATE_SCREEN_ON, CURSOR_POSITION(6, 6), "\u001b7",
				CURSOR_POSITION(1, 1), "\u001b8");
		assertCursorLocation(5, 5);
		run(ALTERNATE_SCREEN_OFF, CURSOR_POSITION(3, 3), "\u001b8");
		assertCursorLocation(0, 1);
		// and 1048 saves and restores as they do
		run(CURSOR_POSITION(2, 4), "\u001b[?1048h", CURSOR_POSITION(6, 1), "\u001b[?1048l");
		assertCursorLocation(1, 3);
	}

	@Test
	public void testClearOnAlternateScreenClearsWhatIsBehindIt() {
		data.setMaxHeight(1000);
		run("secret 1\r\nsecret 2");
		run(ALTERNATE_SCREEN_ON, "Full screen");
		emulator.clearTerminal(); // Clear Terminal while the program shows
		run(ALTERNATE_SCREEN_OFF);
		// what the user cleared does not come back with the shell
		for (int line = 0; line < data.getHeight(); line++) {
			char[] chars = data.getChars(line);
			assertTrue(chars == null || !new String(chars).contains("secret"), "line " + line);
		}
		assertEquals(1000, data.getMaxHeight());
	}

	@Test
	public void testBufferLineLimitWhileOnTheAlternateScreen() {
		emulator.setBufferLineLimit(1000);
		run(ALTERNATE_SCREEN_ON);
		// the normal screen's limit, not the alternate screen's height
		assertEquals(1000, emulator.getBufferLineLimit());
		emulator.setBufferLineLimit(emulator.getBufferLineLimit()); // read and written back
		run(ALTERNATE_SCREEN_OFF);
		assertEquals(1000, data.getMaxHeight());
	}

	@Test
	public void testEscEndsAnOscStringAsItEndsTheOthers() {
		// an ESC that is not an ST drops the command and starts a new sequence: the SGR
		// runs instead of showing as text
		run("\033]0;T\033[1mX");
		assertTextEquals("X");
		// and ESC 7 after it saves the cursor, ESC 8 brings it back
		run("\033]0;U\0337AB\0338C");
		assertTextEquals("XCB");
		// the controls in a string are dropped, an empty or short one is ignored
		run("\033]0;a\nb\007\033]\007\033]0\007D");
		assertEquals(List.of("ab"), control.getAllTitles());
		assertTextEquals("XCD");
	}

	@Test
	public void testSoftResetPutsBackTheModes() {
		// DECSTR: auto wrap back on, origin mode and margins off
		run("\033[?7l\033[2;4r\033[?6h\033[!p", CURSOR_POSITION(1, 1), "X");
		assertCursorLocation(0, 1);
		run(CURSOR_POSITION(1, WINDOW_COLUMNS), "YZ");
		assertTextEquals("X" + " ".repeat(WINDOW_COLUMNS - 2) + "Y", "Z");
		// with parameters or another intermediate it is not DECSTR
		run("\033[?7l\033[1!p\033[!!p", CURSOR_POSITION(3, WINDOW_COLUMNS), "UV");
		assertTextEquals("X" + " ".repeat(WINDOW_COLUMNS - 2) + "Y", "Z", " ".repeat(WINDOW_COLUMNS - 1) + "V");
	}

	@Test
	public void testRepeatOnlyRightAfterTheCharacter() {
		// any sequence between the character and REP leaves nothing to repeat
		run("A\0337\033[3b", "\r\nB\033[?25h\033[3b", "\r\nC\033]0;x\007\033[3b", "\r\nD\033(0\033(B\033[3b");
		assertTextEquals("A", "B", "C", "D");
		// REP after REP repeats again
		run("\r\nE\033[1b\033[1b");
		assertTextEquals("A", "B", "C", "D", "EEE");
	}

	@Test
	public void testTabStopsClearedStayClearedOnWiderScreens() {
		emulator.setDimensions(WINDOW_LINES, 20);
		run("\033[3g");
		emulator.setDimensions(WINDOW_LINES, 40);
		// no stop left: the tab goes to the last column
		run("\tX");
		assertTextEquals(" ".repeat(39) + "X");
	}

	@Test
	public void testRestoreWithNothingSavedGivesTheDefaultRendition() {
		// ESC 8 with nothing saved brings back the defaults, the rendition too (xterm)
		int line = data.getHeight() - WINDOW_LINES;
		run("\033[31m\0338x");
		TerminalStyle x = data.getStyle(line, 0);
		// and after a full reset, which forgets what was saved
		run("\0337\033c\033[31m\0338y");
		assertAll(() -> assertTextEquals("y"), () -> assertEquals(TerminalStyle.getDefaultStyle(), x),
				() -> assertEquals(TerminalStyle.getDefaultStyle(), data.getStyle(line, 0)));
	}

	/** @return the lines, the cursor and the height that writing the input leaves */
	private static String screenAfter(boolean immediateWrap, String input) throws IOException {
		ITerminalTextData text = TerminalTextDataFactory.makeTerminalTextData();
		VT100Emulator e = new VT100Emulator(text, new MockTerminalControlForText(), null);
		e.resetState();
		e.setDimensions(4, 5);
		text.setMaxHeight(9);
		e.setVT100LineWrapping(!immediateWrap);
		Reader reader = new StringReader(input);
		e.setInputStreamReader(reader);
		e.processText();
		StringJoiner lines = new StringJoiner("|");
		for (int i = 0; i < text.getHeight(); i++) {
			char[] chars = text.getChars(i);
			lines.add(chars == null ? "" : new String(chars));
		}
		return lines + " cursor " + text.getCursorLine() + "," + text.getCursorColumn();
	}

	@Test
	public void testRepeatWritesWhatTheCharactersWould() throws IOException {
		// REP is the character written that many times more: the history and what it evicts too
		for (boolean immediate : new boolean[] { false, true }) {
			for (String c : new String[] { "A", "\u4e2d" }) {
				for (int count = 1; count < 60; count++) {
					String history = "h1\r\nh2\r\nh3\r\nh4\r\nh5\r\n";
					assertEquals(screenAfter(immediate, history + c.repeat(count + 1)),
							screenAfter(immediate, history + c + "\033[" + count + "b"), c + " " + count + " " + immediate);
				}
			}
		}
	}

	@Test
	public void testParametersStopAt65535() {
		// as in xterm, a parameter past 65535 is 65535: no count or position runs over
		String max = Integer.toString(Integer.MAX_VALUE);
		run("\033[1;1H\033[" + max + "CX", "\033[2;1H\033[99999999999CY",
				"\033[3;1Habcdef\033[3;3H\033[" + max + "@", "\033[4;1Habcdef\033[4;3H\033[" + max + "P",
				"\033[5;1Habcdef\033[5;3H\033[" + max + "X");
		assertTextEquals(" ".repeat(WINDOW_COLUMNS - 1) + "X", " ".repeat(WINDOW_COLUMNS - 1) + "Y", "ab", "ab", "ab");
		// in origin mode a far line is the last one of the region
		run("\033[10;12r\033[?6h\033[" + max + ";1H\033[6n");
		assertEquals("\033[3;1R", control.takeOutput());
	}

	/** @return the lines of the screen, each wide character once, without trailing blanks */
	private List<String> screen(int lines) {
		List<String> screen = new ArrayList<>();
		for (int line = data.getHeight() - lines; line < data.getHeight(); line++) {
			char[] chars = data.getChars(line);
			StringBuilder text = new StringBuilder();
			for (int col = 0; chars != null && col < chars.length; col++) {
				if (data.getCellWidth(line, col) != 0) {
					text.append(chars[col] == '\0' ? ' ' : chars[col]);
				}
			}
			screen.add(text.toString().stripTrailing());
		}
		return screen;
	}

	@Test
	public void testConsoleLayoutJoinsAndSplitsWrappedLines() {
		// as the Windows console lays out its screen on a resize (ConPTY does not draw it again)
		emulator.setConsoleLayout(true);
		emulator.setVT100LineWrapping(true);
		emulator.setDimensions(4, 10);
		run("abcdefghijKLM\r\nxyz");
		assertEquals(List.of("abcdefghij", "KLM", "xyz", ""), screen(4));
		emulator.setDimensions(4, 20);
		assertAll(() -> assertEquals(List.of("abcdefghijKLM", "xyz", "", ""), screen(4)),
				() -> assertCursorLocation(data.getHeight() - 4 + 1, 3));
		emulator.setDimensions(4, 5);
		assertAll(() -> assertEquals(List.of("abcde", "fghij", "KLM", "xyz"), screen(4)),
				() -> assertCursorLocation(data.getHeight() - 4 + 3, 3));
		// what went off the top is in the history
		emulator.setDimensions(3, 5);
		assertEquals(List.of("fghij", "KLM", "xyz"), screen(3));
		assertEquals("abcde", new String(data.getChars(data.getHeight() - 4)));
	}

	@Test
	public void testConsoleLayoutDropsTheCellAWideCharacterLeft() {
		emulator.setConsoleLayout(true);
		emulator.setVT100LineWrapping(true);
		emulator.setDimensions(3, 5);
		// a b and \ud55c take four cells: \uae00 goes to the next line, the last cell left empty
		run("ab\ud55c\uae00!");
		assertEquals(List.of("ab\ud55c", "\uae00!", ""), screen(3));
		emulator.setDimensions(3, 10);
		assertEquals(List.of("ab\ud55c\uae00!", "", ""), screen(3));
		// narrower again, the wide character goes whole to the next line; the cursor's
		// cell after "!" does not fit either, so "ab" goes up into the history
		emulator.setDimensions(3, 3);
		assertAll(() -> assertEquals(List.of("\ud55c", "\uae00!", ""), screen(3)),
				() -> assertCursorLocation(data.getHeight() - 1, 0),
				() -> assertEquals("ab", new String(data.getChars(data.getHeight() - 4)).replace("\0", "")));
	}

	@Test
	public void testConsoleLayoutTallerAddsEmptyLinesBelow() {
		emulator.setConsoleLayout(true);
		emulator.setDimensions(3, 10);
		run("1\r\n2\r\n3\r\n4\r\n5");
		assertEquals(List.of("3", "4", "5"), screen(3));
		// the console does not bring back what scrolled off: it is not its own
		emulator.setDimensions(5, 10);
		assertAll(() -> assertEquals(List.of("3", "4", "5", "", ""), screen(5)),
				() -> assertCursorLocation(data.getHeight() - 5 + 2, 1));
		// shorter, the lines below the cursor go first
		emulator.setDimensions(3, 10);
		assertEquals(List.of("3", "4", "5"), screen(3));
		emulator.setDimensions(2, 10);
		assertEquals(List.of("4", "5"), screen(2));
	}

	@Test
	public void testConsoleLayoutKeepsTheCursorsDistanceFromTheText() {
		emulator.setConsoleLayout(true);
		emulator.setVT100LineWrapping(true);
		emulator.setDimensions(3, 10);
		// the cursor stands three cells after "abcdef": the line reaches as far as it
		run("abcdef\033[3C");
		emulator.setDimensions(3, 4);
		assertAll(() -> assertEquals(List.of("abcd", "ef", ""), screen(3)),
				() -> assertCursorLocation(data.getHeight() - 3 + 2, 1));
	}

	@Test
	public void testWithoutConsoleLayoutAResizeKeepsTheLines() {
		// what other connectors get: no lines laid out again
		emulator.setVT100LineWrapping(true);
		emulator.setDimensions(4, 10);
		run("abcdefghijKLM");
		emulator.setDimensions(4, 20);
		assertEquals("abcdefghij", screen(4).get(screen(4).indexOf("abcdefghij")));
	}
}
