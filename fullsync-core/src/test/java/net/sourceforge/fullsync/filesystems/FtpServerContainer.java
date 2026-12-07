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

import java.nio.file.Paths;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import com.github.dockerjava.api.model.Capability;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;

import net.sourceforge.fullsync.ConnectionDescription;

/**
 * FTP server reachable through mapped ports, so it doesn't depend on host networking.
 */
public class FtpServerContainer extends GenericContainer<FtpServerContainer> {
	public static final String USER_HOME = "/home/SampleUser";
	private static final String HOST = "127.0.0.1";
	private static final String USER_NAME = "SampleUser";
	private static final String USER_PASSWORD = "Sample";
	private static final int CONTROL_PORT = 21;
	private static final int PASSIVE_PORT_COUNT = 10;
	// below the ports operating systems hand out for outgoing connections
	private static final int MIN_PASSIVE_PORT = 20000;
	private static final int MAX_PASSIVE_PORT = 30000;
	private static final int STARTUP_ATTEMPTS = 3;

	public FtpServerContainer(String timeZoneId) {
		super(new ImageFromDockerfile().withFileFromPath(".", Paths.get("../containers/pure-ftpd")).withBuildArg("TIMEZONE", timeZoneId));
		withEnv("FTP_USER_NAME", USER_NAME);
		withEnv("FTP_USER_PASS", USER_PASSWORD);
		withEnv("FTP_USER_HOME", USER_HOME);
		withEnv("PUBLICHOST", HOST);
		withExposedPorts(CONTROL_PORT);
		// pure-ftpd doesn't start without them
		withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withCapAdd(Capability.DAC_READ_SEARCH, Capability.SYS_NICE));
		// starting fails if one of the randomly chosen passive ports is in use
		withStartupAttempts(STARTUP_ATTEMPTS);
	}

	/**
	 * The server announces the passive ports to the client, so they have to be the same on both sides. Tests run in parallel,
	 * so every server needs its own ports, chosen anew for every attempt to start it.
	 */
	@Override
	protected void configure() {
		var firstPassivePort = ThreadLocalRandom.current().nextInt(MIN_PASSIVE_PORT, MAX_PASSIVE_PORT - PASSIVE_PORT_COUNT);
		var lastPassivePort = (firstPassivePort + PASSIVE_PORT_COUNT) - 1;
		withEnv("FTP_PASSIVE_PORTS", firstPassivePort + ":" + lastPassivePort);
		setPortBindings(IntStream.rangeClosed(firstPassivePort, lastPassivePort).mapToObj(port -> port + ":" + port).toList());
	}

	public ConnectionDescription.Builder getConnectionDescription() {
		var builder = new ConnectionDescription.Builder();
		builder.setScheme("ftp");
		builder.setBufferStrategy("");
		builder.setHost(HOST);
		builder.setPort(getMappedPort(CONTROL_PORT));
		builder.setPath("/");
		builder.setUsername(USER_NAME);
		builder.setPassword(USER_PASSWORD);
		return builder;
	}
}
