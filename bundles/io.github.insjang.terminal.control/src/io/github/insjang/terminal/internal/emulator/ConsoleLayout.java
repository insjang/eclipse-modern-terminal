/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.insjang.terminal.internal.emulator;

import io.github.insjang.terminal.internal.model.TerminalTextDataStore;
import io.github.insjang.terminal.model.ITerminalTextData;

/**
 * How the Windows console lays out its screen when the terminal is resized, for a
 * program that runs in it (ConPTY). The console keeps a screen of its own and,
 * after a resize, writes to the terminal at positions in that screen without
 * drawing it again: the terminal has to lay its screen out the same way, or what
 * comes next lands on the wrong lines (two lines run together, a prompt printed
 * twice). As the console does (TextBuffer::Reflow and
 * SCREEN_INFORMATION::ResizeWithReflow of microsoft/terminal):
 * <ul>
 * <li>a narrower or wider screen lays the lines of the screen out again at the
 * new width, a line the console wrapped joined with the next one; the history is
 * not the console's and stays as it is</li>
 * <li>a wide character that no longer fits at the end of a line goes to the next
 * one, the last cell left empty</li>
 * <li>a line ends after its last character that is not a space, the cursor's line
 * not before the cursor</li>
 * <li>a taller screen gets empty lines below; a shorter one loses the lines below
 * the cursor first, and then lines at the top, which go into the history</li>
 * </ul>
 */
final class ConsoleLayout {

	private ConsoleLayout() {
	}

	/** what the screen is after the resize */
	record Result(ITerminalTextData lines, int count, int cursorLine, int cursorColumn) {
	}

	/**
	 * @param data        the text, history and screen
	 * @param top         the first line of the screen in <code>data</code>
	 * @param lines       the lines of the screen
	 * @param width       the width the screen is laid out at now
	 * @param newWidth    the width to lay it out at
	 * @param newLines    the lines of the console's screen while it lays it out: the
	 *                    old ones, or the new ones if there are more
	 * @param cursorLine  the cursor on the screen
	 * @return the screen laid out at the new width: its lines, of which the last
	 *         <code>newLines</code> are what the console keeps, and the cursor in them
	 */
	static Result reflow(ITerminalTextData data, int top, int lines, int width, int newWidth, int newLines,
			int cursorLine, int cursorColumn) {
		int lastText = -1;
		for (int y = lines - 1; y >= 0 && lastText < 0; y--) {
			if (lastText(data, top + y, width) > 0) {
				lastText = y;
			}
		}
		int oldHeight = Math.max(lastText, cursorLine) + 1;
		TerminalTextDataStore out = new TerminalTextDataStore();
		// a line of the old screen takes at most this many at the new width
		int perLine = (width + newWidth - 1) / Math.max(1, newWidth - 1) + 1;
		out.setDimensions(oldHeight * perLine + newLines, newWidth);
		int newY = 0, newX = 0;
		int newCursorLine = 0, newCursorColumn = 0;
		// a line past the screen below the cursor would push the cursor's line off it
		int limit = Integer.MAX_VALUE;
		for (int y = 0; y < oldHeight && newY < limit; y++) {
			int line = top + y;
			boolean wrapped = data.isWrappedLine(line);
			int end = wrapped ? wrappedEnd(data, line, width) : lastText(data, line, width);
			if (y == cursorLine) {
				// the cursor keeps its distance from the text before it
				end = Math.max(end, cursorColumn + 1);
			}
			if (newX == 0 && data.getLineMark(line) != 0) {
				out.setLineMark(newY, data.getLineMark(line));
			}
			for (int x = 0; x < end && newY < limit;) {
				int cells = Math.min(Math.max(1, data.getCellWidth(line, x)), width - x);
				if (newX + cells > newWidth) {
					// the console wraps here; a wide character that does not fit leaves the
					// last cell empty
					out.setWrappedLine(newY);
					newY++;
					newX = 0;
					if (newY >= limit) {
						break;
					}
				}
				copy(data, line, x, cells, out, newY, newX);
				if (y == cursorLine && cursorColumn >= x && cursorColumn < x + cells) {
					newCursorLine = newY;
					newCursorColumn = newX;
					limit = newY + newLines;
				}
				x += cells;
				newX += cells;
			}
			if (!wrapped) {
				// the cells past the text keep their colours, as far as the new line goes
				for (int x = end; x < width && newX < newWidth && newY < limit; x++, newX++) {
					blank(data, line, x, out, newY, newX);
				}
				newY++;
				newX = 0;
			}
		}
		if (newX != 0) {
			newY++;
		}
		// the empty lines below the text keep their colours too
		for (int y = oldHeight; y < lines && newY < newLines; y++, newY++) {
			for (int x = 0; x < Math.min(width, newWidth); x++) {
				blank(data, top + y, x, out, newY, x);
			}
		}
		int count = Math.max(Math.min(newY, limit), newCursorLine + 1);
		return new Result(out, count, newCursorLine, newCursorColumn);
	}

	/** Copies the colours of an empty cell. */
	private static void blank(ITerminalTextData from, int line, int x, ITerminalTextData to, int toLine, int toX) {
		if (from.getStyle(line, x) != null) {
			to.setChar(toLine, toX, '\0', from.getStyle(line, x));
		}
	}

	/** @return where the text of a line ends: after its last cell that is not empty or a space */
	private static int lastText(ITerminalTextData data, int line, int width) {
		char[] chars = data.getChars(line);
		if (chars == null) {
			return 0;
		}
		for (int x = Math.min(width, chars.length) - 1; x >= 0; x--) {
			char c = chars[x];
			if (c != ' ' && c != '\0') {
				return x + 1;
			}
			if (c == '\0' && x > 0 && data.getCellWidth(line, x) == 0) {
				return x + 1; // the second cell of a wide character
			}
		}
		return 0;
	}

	/**
	 * @return where the text of a line that wraps ends: at the margin, before it
	 *         when a wide character that did not fit left the last cell empty
	 */
	private static int wrappedEnd(ITerminalTextData data, int line, int width) {
		if (width < 2) {
			return width;
		}
		// a line only wraps once the margin is reached: an empty last cell is the one
		// a wide character left (a line may hold fewer cells than the screen is wide)
		char[] chars = data.getChars(line);
		boolean empty = chars == null || chars.length < width
				|| chars[width - 1] == '\0' && data.getCellWidth(line, width - 1) != 0;
		return empty ? width - 1 : width;
	}

	/** Copies a character, all its cells, with its style, cluster and link. */
	private static void copy(ITerminalTextData from, int line, int x, int cells, ITerminalTextData to, int toLine,
			int toX) {
		char[] chars = new char[cells];
		for (int i = 0; i < cells; i++) {
			chars[i] = from.getChar(line, x + i);
		}
		to.setChars(toLine, toX, chars, from.getStyle(line, x));
		String cluster = from.getCluster(line, x);
		if (cluster != null) {
			to.setCluster(toLine, toX, cluster, cells);
		}
		for (int i = 0; i < cells; i++) {
			String link = from.getLink(line, x + i);
			if (link != null) {
				to.setLink(toLine, toX + i, link);
			}
		}
	}
}
