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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledOnOs;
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
		return getConnectionDescription(testingDst.getAbsolutePath());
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

	private ConnectionDescription getConnectionDescription(final String path) {
		var builder = new ConnectionDescription.Builder();
		builder.setScheme("file");
		builder.setBufferStrategy("");
		builder.setPath(path);
		return builder.build();
	}

	/**
	 * The publish tests pass when a connection wrongly sees empty folders, this one accesses the files directly.
	 *
	 * @param path any path that refers to testingDst
	 */
	private void assertFilesResolveBelow(final String path) throws Exception {
		var existingFile = "existing.txt";
		var existingDir = "existing dir";
		var newFile = "new.txt";
		var content = "content";
		var lm = getLastModified();
		createNewFileWithContents(testingDst, existingDir + "/" + existingFile, lm, content);
		try (var connection = createConnection(getConnectionDescription(path), false)) {
			var root = connection.getRoot();
			assertTrue(root.exists(), "root exists: " + path);
			var dir = root.getChild(existingDir);
			assertNotNull(dir, "directory found in " + path);
			var file = dir.getChild(existingFile);
			assertNotNull(file, "file found in " + path);
			try (var in = file.getInputStream()) {
				assertEquals(content, new String(in.readAllBytes(), StandardCharsets.UTF_8));
			}
			try (var out = dir.createChild(newFile, false).getOutputStream()) {
				out.write(content.getBytes(StandardCharsets.UTF_8));
			}
		}
		assertEquals(content, Files.readString(new File(new File(testingDst, existingDir), newFile).toPath()));
	}

	private static int subst(final String... args) throws Exception {
		var command = new ArrayList<>(List.of("subst"));
		command.addAll(List.of(args));
		return new ProcessBuilder(command).inheritIO().start().waitFor();
	}

	@Test
	public void testFilesResolveBelowDestination() throws Exception {
		assertFilesResolveBelow(testingDst.getAbsolutePath());
	}

	/**
	 * The form a path has in a profile that was migrated from an URI.
	 */
	@Test
	@EnabledOnOs(OS.WINDOWS)
	public void testFilesResolveBelowUriStylePath() throws Exception {
		assertFilesResolveBelow("/" + testingDst.getAbsolutePath().replace(File.separatorChar, '/'));
	}

	@Test
	@EnabledOnOs(OS.WINDOWS)
	public void testFilesResolveBelowUncPath() throws Exception {
		var dst = testingDst.toPath().toAbsolutePath();
		var drive = dst.getRoot().toString();
		// the administrative share of the drive: C:\dir is \\localhost\C$\dir
		var share = "\\\\localhost\\" + drive.substring(0, drive.indexOf(':')) + "$\\";
		var unc = share + dst.getRoot().relativize(dst);
		assumeTrue(new File(unc).isDirectory(), "not accessible: " + unc);
		assertFilesResolveBelow(unc);
	}

	@Test
	@EnabledOnOs(OS.WINDOWS)
	public void testFilesResolveBelowDriveRoot() throws Exception {
		var usedRoots = Arrays.stream(File.listRoots()).map(File::getPath).collect(Collectors.toSet());
		var drive = IntStream.rangeClosed('D', 'Z')
			.mapToObj(letter -> (char) letter + ":")
			.filter(d -> !usedRoots.contains(d + File.separator))
			.findFirst()
			.orElse(null);
		assumeTrue(null != drive, "no unused drive letter");
		// makes testingDst the root of a drive
		assumeTrue(0 == subst(drive, testingDst.getAbsolutePath()), "subst failed");
		try {
			assertFilesResolveBelow(drive + File.separator);
		}
		finally {
			subst(drive, "/D");
		}
	}
}
