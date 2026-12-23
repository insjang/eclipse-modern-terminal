/*******************************************************************************
 * Copyright (c) 2026 insjang and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.insjang.terminal.view.ui.internal.tabs;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Paths as the shells of local terminals on Windows write them (WSL, Git Bash, a file URI), and as
 * Windows writes them. Pure string work, the same on every system, except {@link #wslDistributions()}.
 */
public final class ShellPaths {
	private static final Pattern WSL_DRIVE = Pattern.compile("/mnt/([a-zA-Z])(/.*)?"); //$NON-NLS-1$
	private static final Pattern MSYS_DRIVE = Pattern.compile("/([a-zA-Z])(/.*)?"); //$NON-NLS-1$
	private static final Pattern URI_DRIVE = Pattern.compile("/([a-zA-Z]):([/\\\\].*)?"); //$NON-NLS-1$
	private static final String LXSS = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Lxss"; //$NON-NLS-1$
	private static final Pattern LXSS_DEFAULT = Pattern.compile("(?m)^\\s+DefaultDistribution\\s+REG_SZ\\s+(\\{[^}]+\\})"); //$NON-NLS-1$
	private static final Pattern LXSS_NAME = Pattern.compile("(?m)^\\s+DistributionName\\s+REG_SZ\\s+(\\S+)"); //$NON-NLS-1$
	private static final Pattern LXSS_INSTALLED = Pattern.compile("(?m)^\\s+State\\s+REG_DWORD\\s+0x1\\s*$"); //$NON-NLS-1$
	private static List<String> distributions;

	private ShellPaths() {
	}

	/**
	 * The WSL distribution a shell runs in: the name after -d or --distribution of wsl.exe, "" for the
	 * default one (wsl.exe without it, or the old System32\bash.exe), null if the shell is not WSL.
	 */
	public static String wslDistribution(String shell, String arguments) {
		String s = shell == null ? "" : shell.replace('\\', '/').toLowerCase(Locale.ROOT); //$NON-NLS-1$
		if (s.endsWith("/system32/bash.exe")) { //$NON-NLS-1$
			return ""; //$NON-NLS-1$
		}
		if (!s.equals("wsl.exe") && !s.equals("wsl") && !s.endsWith("/wsl.exe")) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			return null;
		}
		String[] args = arguments == null ? new String[0] : arguments.trim().split("\\s+"); //$NON-NLS-1$
		for (int i = 0; i < args.length - 1; i++) {
			if (args[i].equals("-d") || args[i].equals("--distribution")) { //$NON-NLS-1$ //$NON-NLS-2$
				return args[i + 1].replace("\"", ""); //$NON-NLS-1$ //$NON-NLS-2$
			}
		}
		return ""; //$NON-NLS-1$
	}

	/**
	 * A path as a shell on Windows reports it, as a Windows path: in WSL (distribution not null)
	 * /mnt/d/a is D:\a and the rest is under \\wsl.localhost\&lt;distribution&gt; (unknown when the
	 * distribution is ""); elsewhere /D:/a (a file URI) and /d/a (Git Bash) are D:\a. Null if it
	 * cannot be told.
	 */
	public static String toWindows(String path, String distribution) {
		if (!path.startsWith("/")) { //$NON-NLS-1$
			return null;
		}
		Matcher uri = URI_DRIVE.matcher(path);
		if (uri.matches()) {
			return drive(uri.group(1), uri.group(2));
		}
		if (distribution != null) {
			Matcher drive = WSL_DRIVE.matcher(path);
			if (drive.matches()) {
				return drive(drive.group(1), drive.group(2));
			}
			return distribution.isEmpty() ? null : "\\\\wsl.localhost\\" + distribution + path.replace('/', '\\'); //$NON-NLS-1$
		}
		Matcher msys = MSYS_DRIVE.matcher(path);
		return msys.matches() ? drive(msys.group(1), msys.group(2)) : null;
	}

	private static String drive(String letter, String rest) {
		return letter.toUpperCase(Locale.ROOT) + ":" + (rest == null ? "\\" : rest.replace('/', '\\')); //$NON-NLS-1$ //$NON-NLS-2$
	}

	/** C:\a\b is /mnt/c/a/b, \\wsl$\Ubuntu\home\a (or \\wsl.localhost\...) is /home/a. */
	public static String toWsl(String path) {
		String p = path.replace('\\', '/');
		String lower = p.toLowerCase(Locale.ROOT);
		if (lower.startsWith("//wsl$/") || lower.startsWith("//wsl.localhost/")) { //$NON-NLS-1$ //$NON-NLS-2$
			int slash = p.indexOf('/', p.indexOf('/', 2) + 1);
			return slash == -1 ? "/" : p.substring(slash); //$NON-NLS-1$
		}
		return hasDrive(p) ? "/mnt/" + Character.toLowerCase(p.charAt(0)) + p.substring(2) : p; //$NON-NLS-1$
	}

	/** C:\a\b is /c/a/b, as Git Bash sees it. */
	public static String toMsys(String path) {
		String p = path.replace('\\', '/');
		return hasDrive(p) ? "/" + Character.toLowerCase(p.charAt(0)) + p.substring(2) : p; //$NON-NLS-1$
	}

	private static boolean hasDrive(String p) {
		return p.length() >= 2 && p.charAt(1) == ':' && Character.isLetter(p.charAt(0));
	}

	/**
	 * The distributions in what reg.exe prints of the Lxss key: installed ones (State 1), the default one
	 * first, without Docker Desktop's own.
	 */
	public static List<String> wslDistributions(String registry) {
		List<String> names = new ArrayList<>();
		Matcher defaultId = LXSS_DEFAULT.matcher(registry);
		String first = defaultId.find() ? defaultId.group(1) : null;
		for (String key : registry.split("(?m)^(?=HKEY_)")) { //$NON-NLS-1$
			Matcher name = LXSS_NAME.matcher(key);
			if (name.find() && LXSS_INSTALLED.matcher(key).find() && !name.group(1).startsWith("docker-desktop")) { //$NON-NLS-1$
				boolean isDefault = first != null && key.lines().findFirst().orElse("").strip().endsWith(first); //$NON-NLS-1$
				names.add(isDefault ? 0 : names.size(), name.group(1));
			}
		}
		return names;
	}

	/**
	 * The WSL distributions, the default one first; empty without WSL. Read from the registry, never from
	 * wsl.exe: Windows has that file without WSL too, and there it opens a console window asking to install WSL.
	 */
	// ponytail: asks once, on the first use, and keeps the answer until restart
	public static synchronized List<String> wslDistributions() {
		if (distributions == null) {
			distributions = List.of();
			try {
				Process reg = new ProcessBuilder(System.getenv("windir") + "\\System32\\reg.exe", "query", LXSS, "/s") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
						.redirectErrorStream(true).start();
				reg.getOutputStream().close();
				distributions = wslDistributions(new String(reg.getInputStream().readAllBytes(),
						System.getProperty("sun.jnu.encoding"))); //$NON-NLS-1$
			} catch (IOException e) {
				// not Windows
			}
		}
		return distributions;
	}
}
