/*
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor,
 * Boston, MA 02110-1301, USA.
 *
 * For information about the authors of this project Have a look
 * at the AUTHORS file in the root of this project.
 */
package net.sourceforge.fullsync.ui;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;

import java.lang.reflect.Proxy;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtbot.swt.finder.SWTBot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import net.sourceforge.fullsync.Preferences;
import net.sourceforge.fullsync.WindowState;

/**
 * Proof of concept for a SWTBot driven GUI test.
 *
 * SWTBot must not run on the UI thread, and on macOS the UI thread must be the first thread of the JVM,
 * which is the thread JUnit runs the test on (given -XstartOnFirstThread). So the test thread owns the Display
 * and runs the event loop, while the bot drives the UI from a second thread.
 */
class WizardDialogSWTBotTest {
	private static final String TITLE = "SWTBot proof of concept"; //$NON-NLS-1$

	private Display display;
	private Shell parent;

	@BeforeEach
	void createDisplay() {
		display = new Display();
		parent = new Shell(display);
	}

	@AfterEach
	void disposeDisplay() {
		display.dispose();
	}

	@Test
	@Timeout(value = 60, unit = TimeUnit.SECONDS)
	void cancelButtonClosesTheDialog() throws Exception {
		var cancelled = new AtomicBoolean();
		var dialog = new TestDialog(parent, cancelled);
		dialog.fontRepository = new FontRepository(display);
		dialog.imageRepository = new ImageRepository(display);
		dialog.preferences = windowStatePreferences();

		var botResult = CompletableFuture.runAsync(() -> {
			var bot = new SWTBot();
			bot.shell(TITLE).activate();
			bot.button(Messages.getString("ProfileDetailsPage.Cancel")).click(); //$NON-NLS-1$
		});
		botResult.whenComplete((result, failure) -> {
			if (null != failure) {
				// the dialog would stay open forever: close it so that show() returns
				display.asyncExec(parent::dispose);
			}
			display.wake();
		});

		// blocks in the nested event loop of the dialog until the dialog is closed
		dialog.show();
		// the bot still waits for the UI thread to process the events that follow the click
		while (!botResult.isDone()) {
			if (!display.readAndDispatch()) {
				display.sleep();
			}
		}

		botResult.get();
		assertThat("cancel() was called", cancelled.get(), is(true));
		assertThat("dialog shell is disposed", dialog.getShell().isDisposed(), is(true));
		assertThat("no dialog shell is left open", display.getActiveShell(), is(nullValue()));
	}

	private static Preferences windowStatePreferences() {
		return (Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(), new Class<?>[] {
			Preferences.class
		}, (proxy, method, args) -> "getWindowState".equals(method.getName()) ? new WindowState() : null); //$NON-NLS-1$
	}

	private static class TestDialog extends WizardDialog {
		private final AtomicBoolean cancelled;

		TestDialog(Shell parent, AtomicBoolean cancelled) {
			super(parent);
			this.cancelled = cancelled;
		}

		@Override
		public String getTitle() {
			return TITLE;
		}

		@Override
		public String getCaption() {
			return TITLE;
		}

		@Override
		public String getDescription() {
			return TITLE;
		}

		@Override
		public String getIconName() {
			return null;
		}

		@Override
		public String getImageName() {
			return null;
		}

		@Override
		public void createContent(Composite content) {
		}

		@Override
		public boolean apply() {
			return true;
		}

		@Override
		public boolean cancel() {
			cancelled.set(true);
			return true;
		}
	}
}
