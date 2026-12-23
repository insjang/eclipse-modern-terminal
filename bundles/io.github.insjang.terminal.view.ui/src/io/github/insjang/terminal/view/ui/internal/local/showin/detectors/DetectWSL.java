/*******************************************************************************
 * Copyright (c) 2021 Kichwa Coders Canada Inc. and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.insjang.terminal.view.ui.internal.local.showin.detectors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import io.github.insjang.terminal.view.ui.IExternalExecutablesProperties;
import io.github.insjang.terminal.view.ui.internal.local.showin.IDetectExternalExecutable;
import io.github.insjang.terminal.view.ui.internal.tabs.ShellPaths;

public class DetectWSL implements IDetectExternalExecutable {

	private List<Map<String, String>> result = null;
	private WslDetectJob detectJob = null;

	public DetectWSL() {
		if (!Platform.OS_WIN32.equals(Platform.getOS())) {
			result = Collections.emptyList();
		}
	}

	@Override
	public boolean hasEntries() {
		return !getEntries().isEmpty();
	}

	@Override
	public List<Map<String, String>> getEntries(List<Map<String, String>> externalExecutables) {
		List<Map<String, String>> newEntries = new ArrayList<>();
		var entries = getEntries();
		for (var map : entries) {
			String name = map.get(IExternalExecutablesProperties.PROP_NAME);
			if (externalExecutables.stream().map(m -> m.get(IExternalExecutablesProperties.PROP_NAME))
					.noneMatch(Predicate.isEqual(name))) {
				newEntries.add(map);
			}
		}
		return newEntries;
	}

	private synchronized List<Map<String, String>> getEntries() {
		// getEntries can be called in many contexts, even from within
		// menu creation (see Bug 574519). Therefore we spawn a job to
		// get the real entries, which means until the job is done, this
		// method will return no entries.
		if (result != null) {
			return result;
		}
		if (detectJob == null) {
			detectJob = new WslDetectJob();
			detectJob.schedule();
		}
		if (Job.getJobManager().isSuspended()) {
			return Collections.emptyList(); // Eclipse is starting: the job runs once jobs resume, a join only warns
		}
		try {
			if (detectJob.join(10, null) && detectJob.result != null) { // Suspended jobs return early from join()
				result = detectJob.result;
				detectJob = null;
			} else {
				return Collections.emptyList();
			}
		} catch (OperationCanceledException | InterruptedException e) {
			result = Collections.emptyList();
			detectJob = null;
		}
		return result;
	}

	private static class WslDetectJob extends Job {
		private List<Map<String, String>> result = null;

		public WslDetectJob() {
			super("Detect WSL Instances"); //$NON-NLS-1$
			setSystem(true);
		}

		@Override
		protected IStatus run(IProgressMonitor monitor) {
			if (result == null) {
				String wsl = System.getenv("windir") + "\\System32\\wsl.exe"; //$NON-NLS-1$ //$NON-NLS-2$
				List<Map<String, String>> found = new ArrayList<>();
				for (String distribution : ShellPaths.wslDistributions()) {
					Map<String, String> m = new HashMap<>();
					m.put(IExternalExecutablesProperties.PROP_NAME, distribution + " (WSL)"); //$NON-NLS-1$
					m.put(IExternalExecutablesProperties.PROP_PATH, wsl);
					m.put(IExternalExecutablesProperties.PROP_ARGS, "--distribution " + distribution); //$NON-NLS-1$
					m.put(IExternalExecutablesProperties.PROP_TRANSLATE, Boolean.TRUE.toString());
					found.add(m);
				}
				result = found;
			}
			return Status.OK_STATUS;
		}

	}

}
