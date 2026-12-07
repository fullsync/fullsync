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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.TimeZone;

import org.apache.commons.vfs2.FileSystemOptions;
import org.apache.commons.vfs2.VFS;
import org.apache.commons.vfs2.provider.ftp.FtpFileSystemConfigBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import net.sourceforge.fullsync.ConnectionDescription;

@Testcontainers(disabledWithoutDocker = true)
public class FTPModificationTimeTest {
	private static final String FILE_NAME = "file.txt";
	// both have no daylight saving time and are further apart than any two time zones a test could run in
	private static final String SERVER_TIME_ZONE = TimeZone.getDefault().getRawOffset() > 0 ? "Pacific/Pago_Pago" : "Pacific/Kiritimati";
	// recent enough for the listing to contain the time of day, with seconds a listing can't contain
	private static final Instant LAST_MODIFIED = Instant.now().minus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES).plusSeconds(7);

	@Container
	private static final FtpServerContainer ftp = new FtpServerContainer(SERVER_TIME_ZONE);

	@BeforeEach
	public void createFile() throws Exception {
		var result = ftp.execInContainer("touch", "-d", "@" + LAST_MODIFIED.getEpochSecond(),
			FtpServerContainer.USER_HOME + "/" + FILE_NAME);
		assertEquals(0, result.getExitCode(), result.getStderr());
	}

	private long listingLastModified(ConnectionDescription description) throws Exception {
		var options = new FileSystemOptions();
		new FTPAuthenticationProvider().authSetup(description, options);
		// behave like a server that can't report modification times in UTC
		FtpFileSystemConfigBuilder.getInstance().setMdtmLastModifiedTime(options, false);
		var file = VFS.getManager().resolveFile(description.getURI().toString(), options).resolveFile(FILE_NAME);
		return file.getContent().getLastModifiedTime();
	}

	@Test
	public void modificationTimeIsIndependentOfTheServerTimeZone() throws Exception {
		var connection = new FTPFileSystemConnection(ftp.getConnectionDescription().build(), false);
		var file = connection.getChildren(connection.getRoot()).get(FILE_NAME);
		assertEquals(LAST_MODIFIED.toEpochMilli(), file.getLastModified());
	}

	@Test
	public void listingTimeIsReadInTheServerTimeZoneOfTheProfile() throws Exception {
		var expected = LAST_MODIFIED.truncatedTo(ChronoUnit.MINUTES).toEpochMilli();
		assertNotEquals(expected, listingLastModified(ftp.getConnectionDescription().build()), "server is in another time zone");
		var description = ftp.getConnectionDescription();
		description.setServerTimeZone(SERVER_TIME_ZONE);
		assertEquals(expected, listingLastModified(description.build()));
	}
}
