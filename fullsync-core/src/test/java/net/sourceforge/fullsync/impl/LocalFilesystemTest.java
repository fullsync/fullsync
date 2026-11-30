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
package net.sourceforge.fullsync.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import net.sourceforge.fullsync.ConnectionDescription;

public class LocalFilesystemTest extends FilesystemTestBase {
	@Override
	@BeforeEach
	public void setUpEach() throws Exception {
		super.setUpEach();
	}

	@Override
	@AfterEach
	public void tearDownEach() {
		super.tearDownEach();
	}

	@Override
	protected ConnectionDescription getDestinationConnectionDescription() {
		var dstBuilder = new ConnectionDescription.Builder();
		dstBuilder.setScheme("file");
		dstBuilder.setBufferStrategy("");
		dstBuilder.setPath(testingDst.getAbsolutePath());
		return dstBuilder.build();
	}

	@Override
	@Test
	public void testPublishUpdateNewFile() throws Exception {
		super.testPublishUpdateNewFile();
	}

	@Override
	@Test
	public void testPublishUpdateFolderStartingWithDash() throws Exception {
		super.testPublishUpdateFolderStartingWithDash();
	}

	@Override
	@Test
	public void testPublishUpdateIgnoresExistingFile() throws Exception {
		super.testPublishUpdateIgnoresExistingFile();
	}

	@Override
	@Test
	public void testPublishUpdateUpdatesModifiedFile() throws Exception {
		super.testPublishUpdateUpdatesModifiedFile();
	}

	@Test
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "file names can't contain a colon")
	public void testFileNameLookingLikeAnUri() throws Exception {
		var name = "file:notes.txt";
		var content = "content";
		createNewFileWithContents(testingDst, name, getLastModified(), content);
		try (var connection = createConnection(getDestinationConnectionDescription(), false);
			var in = connection.getRoot().getChild(name).getInputStream()) {
			assertEquals(content, new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}
}
