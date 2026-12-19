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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import net.sourceforge.fullsync.ConnectionDescription;

@Testcontainers(disabledWithoutDocker = true)
public class FTPModificationTimeTest {
	private static final String FILE_NAME = "file.txt";
	private static final int FILE_COUNT = 30;
	// both have no daylight saving time and are further apart than any two time zones a test could run in
	private static final String SERVER_TIME_ZONE = TimeZone.getDefault().getRawOffset() > 0 ? "Pacific/Pago_Pago" : "Pacific/Kiritimati";
	// recent enough for the listing to contain the time of day, with seconds a listing can't contain
	private static final Instant LAST_MODIFIED = Instant.now().minus(Duration.ofDays(3)).truncatedTo(ChronoUnit.MINUTES).plusSeconds(7);

	@Container
	private static final FtpServerContainer ftp = new FtpServerContainer(SERVER_TIME_ZONE);

	private static String exec(String... command) throws Exception {
		var result = ftp.execInContainer(command);
		assertEquals(0, result.getExitCode(), result.getStderr());
		return result.getStdout();
	}

	// the server forks for every connection
	private static int countServerProcesses() throws Exception {
		return Integer.parseInt(exec("sh", "-c", "grep -l proftpd /proc/[0-9]*/comm | wc -l").trim());
	}

	@BeforeEach
	public void createFile() throws Exception {
		exec("touch", "-d", "@" + LAST_MODIFIED.getEpochSecond(), FtpServerContainer.USER_HOME + "/" + FILE_NAME);
	}

	private long listingLastModified(ConnectionDescription description) throws Exception {
		var options = new FileSystemOptions();
		new FTPAuthenticationProvider().authSetup(description, options);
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
	public void readingModificationTimesKeepsUsingOneConnection() throws Exception {
		var directory = "many";
		exec("sh", "-c", "mkdir -p \"$0\" && cd \"$0\" && touch $(seq 1 " + FILE_COUNT + ") && chown -R \"$(stat -c %u ..)\" .",
			FtpServerContainer.USER_HOME + "/" + directory);
		var connection = new FTPFileSystemConnection(ftp.getConnectionDescription().build(), false);
		var manyFiles = connection.getChildren(connection.getRoot()).get(directory);
		var sessionsBefore = countServerProcesses();
		assertEquals(FILE_COUNT, connection.getChildren(manyFiles).size());
		assertEquals(sessionsBefore, countServerProcesses());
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
