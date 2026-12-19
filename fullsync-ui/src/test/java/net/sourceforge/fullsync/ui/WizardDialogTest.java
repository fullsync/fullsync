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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.sourceforge.fullsync.Preferences;
import net.sourceforge.fullsync.WindowState;

public class WizardDialogTest {
	private static final int GIVE_UP_AFTER_MS = 10_000;

	private static class TestDialog extends WizardDialog {
		private final boolean cancelAllowed;
		private int cancelCalls;

		TestDialog(Shell parent, boolean cancelAllowed) {
			super(parent);
			this.cancelAllowed = cancelAllowed;
			fontRepository = new FontRepository(parent.getDisplay());
			imageRepository = new ImageRepository(parent.getDisplay());
			preferences = mock(Preferences.class);
			when(preferences.getWindowState(anyString())).thenReturn(new WindowState());
		}

		@Override
		public String getTitle() {
			return "title"; //$NON-NLS-1$
		}

		@Override
		public String getCaption() {
			return "caption"; //$NON-NLS-1$
		}

		@Override
		public String getDescription() {
			return "description"; //$NON-NLS-1$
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
			return false;
		}

		@Override
		public boolean cancel() {
			++cancelCalls;
			return cancelAllowed;
		}
	}

	private Display display;
	private Shell parent;
	private boolean gaveUp;

	@BeforeEach
	public void createDisplay() {
		display = new Display();
		parent = new Shell(display);
	}

	@AfterEach
	public void disposeDisplay() {
		display.dispose();
	}

	/**
	 * show the dialog and request to close it like the close button of the window does.
	 *
	 * @param afterCloseRequest
	 *            executed after everything the close request has scheduled
	 */
	private void showAndRequestClose(TestDialog dialog, Runnable afterCloseRequest) {
		display.asyncExec(() -> {
			dialog.getShell().close();
			display.asyncExec(afterCloseRequest);
		});
		display.timerExec(GIVE_UP_AFTER_MS, () -> {
			gaveUp = true;
			parent.dispose();
		});
		dialog.show();
	}

	@Test
	public void closeIsVetoedWhenCancelIsRefused() {
		var dialog = new TestDialog(parent, false);
		var open = new boolean[1];

		showAndRequestClose(dialog, () -> {
			open[0] = !dialog.getShell().isDisposed();
			parent.dispose();
		});

		assertEquals(1, dialog.cancelCalls);
		assertTrue(open[0], "the dialog must stay open when cancel() refuses to close");
		assertFalse(gaveUp);
	}

	@Test
	public void dialogClosesWhenCancelIsAllowed() {
		var dialog = new TestDialog(parent, true);

		showAndRequestClose(dialog, () -> {});

		assertEquals(1, dialog.cancelCalls);
		assertTrue(dialog.getShell().isDisposed());
		assertFalse(gaveUp, "the dialog must close when cancel() allows it");
	}
}
