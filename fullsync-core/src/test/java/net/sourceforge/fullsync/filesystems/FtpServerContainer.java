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

import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.Ports;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;

import net.sourceforge.fullsync.ConnectionDescription;

/**
 * FTP server reachable through mapped ports, so it doesn't depend on host networking.
 */
public class FtpServerContainer extends GenericContainer<FtpServerContainer> {
	public static final String USER_HOME = "/home/SampleUser";
	private static final String USER_NAME = "SampleUser";
	private static final String USER_PASSWORD = "Sample";
	private static final int CONTROL_PORT = 21;
	private static final int PASSIVE_PORT_COUNT = 10;
	// below the ports operating systems hand out for outgoing connections
	private static final int MIN_PASSIVE_PORT = 20000;
	private static final int MAX_PASSIVE_PORT = 30000;
	private static final int STARTUP_ATTEMPTS = 3;

	public FtpServerContainer(String timeZoneId) {
		super(new ImageFromDockerfile().withFileFromPath(".", Paths.get("../containers/proftpd")).withBuildArg("TIMEZONE", timeZoneId));
		withEnv("FTP_USER_NAME", USER_NAME);
		withEnv("FTP_USER_PASS", USER_PASSWORD);
		withEnv("FTP_USER_HOME", USER_HOME);
		withExposedPorts(CONTROL_PORT);
		// starting fails if one of the randomly chosen passive ports is in use, the modifier runs for every attempt
		withCreateContainerCmdModifier(this::publishPassivePorts);
		withStartupAttempts(STARTUP_ATTEMPTS);
	}

	/**
	 * The server announces its address and the passive ports to the client, so they have to be the ones the client can reach.
	 * Tests run in parallel, so every server needs its own ports.
	 */
	private void publishPassivePorts(CreateContainerCmd cmd) {
		var firstPassivePort = ThreadLocalRandom.current().nextInt(MIN_PASSIVE_PORT, MAX_PASSIVE_PORT - PASSIVE_PORT_COUNT);
		var lastPassivePort = (firstPassivePort + PASSIVE_PORT_COUNT) - 1;
		var env = new ArrayList<>(List.of(cmd.getEnv()));
		env.add("FTP_PASSIVE_PORTS=" + firstPassivePort + ":" + lastPassivePort);
		env.add("PUBLICHOST=" + getHostAddress());
		cmd.withEnv(env);
		var exposedPorts = new ArrayList<>(List.of(cmd.getExposedPorts()));
		var portBindings = cmd.getHostConfig().getPortBindings();
		for (var port = firstPassivePort; port <= lastPassivePort; port++) {
			var exposedPort = ExposedPort.tcp(port);
			exposedPorts.add(exposedPort);
			portBindings.bind(exposedPort, Ports.Binding.bindPort(port));
		}
		cmd.withExposedPorts(exposedPorts);
	}

	// the name of the Docker host might not resolve inside of the container
	private String getHostAddress() {
		try {
			return InetAddress.getByName(getHost()).getHostAddress();
		}
		catch (UnknownHostException e) {
			throw new UncheckedIOException(e);
		}
	}

	public ConnectionDescription.Builder getConnectionDescription() {
		var builder = new ConnectionDescription.Builder();
		builder.setScheme("ftp");
		builder.setBufferStrategy("");
		builder.setHost(getHost());
		builder.setPort(getMappedPort(CONTROL_PORT));
		builder.setPath("/");
		builder.setUsername(USER_NAME);
		builder.setPassword(USER_PASSWORD);
		return builder;
	}
}
