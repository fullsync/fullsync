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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.junit.jupiter.Testcontainers;

import net.sourceforge.fullsync.Action;
import net.sourceforge.fullsync.ActionType;
import net.sourceforge.fullsync.BufferUpdate;
import net.sourceforge.fullsync.ConnectionDescription;
import net.sourceforge.fullsync.FSFile;
import net.sourceforge.fullsync.Location;

@Testcontainers(disabledWithoutDocker = true)
public class SmbFilesystemTest extends FilesystemTestBase {
	private static final String SHARE = "share";
	private static final String SHARE_PATH = "/" + SHARE;
	private static final String USERNAME = "SampleUser";
	private static final String PASSWORD = "Sample";
	private static final int SMB_PORT = 445;
	private final ImageFromDockerfile image = new ImageFromDockerfile().withFileFromPath(".", Paths.get("../containers/samba"));
	private GenericContainer smb;

	/**
	 * @return the directory to export as the share, either testingDst or one of its parents.
	 */
	protected File getShareDir() {
		return testingDst;
	}

	@Override
	@BeforeEach
	public void setUpEach() throws Exception {
		super.setUpEach();
		smb = new GenericContainer(image).withFileSystemBind(getShareDir().getAbsolutePath(), SHARE_PATH, BindMode.READ_WRITE)
			.withEnv("SMB_SHARE_NAME", SHARE)
			.withEnv("SMB_USER_NAME", USERNAME)
			.withEnv("SMB_USER_PASS", PASSWORD)
			.withExposedPorts(SMB_PORT);
		smb.start();
	}

	@Override
	@AfterEach
	public void tearDownEach() {
		try {
			super.tearDownEach();
		}
		finally {
			if (null != smb) {
				smb.stop();
			}
		}
	}

	@Override
	protected ConnectionDescription getDestinationConnectionDescription() {
		var pathBelowShare = getShareDir().toURI().relativize(testingDst.toURI()).getPath();
		var dstBuilder = new ConnectionDescription.Builder();
		dstBuilder.setScheme("smb");
		dstBuilder.setHost(smb.getHost());
		dstBuilder.setPort(smb.getMappedPort(SMB_PORT));
		dstBuilder.setPath(SHARE_PATH + "/" + pathBelowShare);
		dstBuilder.setUsername(USERNAME);
		dstBuilder.setPassword(PASSWORD);
		return dstBuilder.build();
	}

	@Test
	public void testAllOperationsResolveBelowDestination() throws Exception {
		var existingFile = "existing.txt";
		var existingDir = "existing dir";
		var deletedFile = "deleted.txt";
		var newFile = "new.txt";
		var newDir = "new dir";
		var content = "content";
		var newContent = "new content";
		var lm = getLastModified();
		createNewFileWithContents(testingDst, existingFile, lm, content);
		createNewFileWithContents(testingDst, deletedFile, lm, content);
		createNewDir(testingDst, existingDir, lm);
		try (var connection = createConnection(getDestinationConnectionDescription(), false)) {
			var root = connection.getRoot();
			assertTrue(root.exists(), "root exists");
			var names = root.getChildren().stream().map(FSFile::getName).collect(Collectors.toSet());
			assertEquals(Set.of(existingFile, deletedFile, existingDir), names);

			var existing = root.getChild(existingFile);
			try (var in = existing.getInputStream()) {
				assertEquals(content, new String(in.readAllBytes(), StandardCharsets.UTF_8));
			}
			existing.setLastModified(lm - MILLI_SECONDS_PER_DAY);
			existing.writeFileAttributes();
			assertTrue(root.getChild(deletedFile).delete(), "delete");
			assertTrue(root.createChild(newDir, true).makeDirectory(), "makeDirectory");
			try (var out = root.createChild(newFile, false).getOutputStream()) {
				out.write(newContent.getBytes(StandardCharsets.UTF_8));
			}
		}
		assertEquals(lm - MILLI_SECONDS_PER_DAY, new File(testingDst, existingFile).lastModified(),
			"modification time set in " + testingDst);
		assertFalse(new File(testingDst, deletedFile).exists(), "file deleted in " + testingDst);
		assertTrue(new File(testingDst, newDir).isDirectory(), "directory created in " + testingDst);
		assertEquals(newContent, Files.readString(new File(testingDst, newFile).toPath()));
	}

	@Test
	public void testSyncedFileKeepsModificationTime() throws Exception {
		var filename = "sourceFile.txt";
		var dirname = "sub folder";
		var lm = getLastModified() - MILLI_SECONDS_PER_DAY;
		prepareProfile("Publish/Update");
		createNewFileWithContents(testingSrc, dirname + "/" + filename, lm, "content");
		var add = new Action(ActionType.ADD, Location.DESTINATION, BufferUpdate.DESTINATION, "");
		expectation.put(dirname, add);
		expectation.put(filename, add);
		synchronizer.performActions(taskGenerator.execute(profile, false));
		assertEquals(lm, new File(new File(testingDst, dirname), filename).lastModified(), "modification time of the copied file");

		// a destination that kept the time of the copy is reported as changed
		var nothing = new Action(ActionType.NOTHING, Location.NONE, BufferUpdate.NONE, "");
		expectation.put(dirname, nothing);
		expectation.put(filename, nothing);
		taskGenerator.execute(profile, false);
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
}
