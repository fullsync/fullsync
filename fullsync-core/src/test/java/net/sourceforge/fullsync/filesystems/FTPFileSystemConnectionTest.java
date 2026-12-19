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
package net.sourceforge.fullsync.filesystems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.apache.commons.vfs2.FileName;
import org.apache.commons.vfs2.provider.ftp.FtpClient;
import org.apache.commons.vfs2.provider.ftp.FtpFileSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class FTPFileSystemConnectionTest {
	private static final String PATH = "file.txt";
	private static final long LISTING_TIME = 60_000;
	private static final Instant MDTM_TIME = Instant.ofEpochSecond(67);

	private final FtpFileSystem fileSystem = mock(FtpFileSystem.class);
	private final FtpClient client = mock(FtpClient.class);
	private final FileName file = mock(FileName.class);

	@BeforeEach
	public void setUp() throws Exception {
		var rootName = mock(FileName.class);
		when(rootName.getRelativeName(file)).thenReturn(PATH);
		when(fileSystem.getRootName()).thenReturn(rootName);
		when(fileSystem.getClient()).thenReturn(client);
	}

	private long getLastModified() throws Exception {
		var lastModified = FTPFileSystemConnection.getLastModified(fileSystem, file, LISTING_TIME);
		verify(fileSystem).putClient(client);
		return lastModified;
	}

	@Test
	public void modificationTimeIsRequestedFromTheServer() throws Exception {
		when(client.hasFeature("MDTM")).thenReturn(true);
		when(client.mdtmInstant(PATH)).thenReturn(MDTM_TIME);
		assertEquals(MDTM_TIME.toEpochMilli(), getLastModified());
	}

	@Test
	public void listingTimeIsUsedIfTheServerCannotBeAsked() throws Exception {
		when(client.hasFeature("MDTM")).thenReturn(false);
		assertEquals(LISTING_TIME, getLastModified());
	}

	@Test
	public void listingTimeIsUsedIfTheServerRejectsTheRequest() throws Exception {
		when(client.hasFeature("MDTM")).thenReturn(true);
		when(client.mdtmInstant(PATH)).thenThrow(new NullPointerException());
		assertEquals(LISTING_TIME, getLastModified());
	}
}
