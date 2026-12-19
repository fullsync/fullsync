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
package net.sourceforge.fullsync;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;

public class ConnectionDescriptionTest {
	private static ConnectionDescription saveAndLoad(ConnectionDescription description) throws Exception {
		var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		return ConnectionDescription.unserialize(description.serialize("Destination", doc));
	}

	private static ConnectionDescription.Builder ftpBuilder() {
		var builder = new ConnectionDescription.Builder();
		builder.setScheme("ftp");
		builder.setHost("example.org");
		builder.setPath("/");
		return builder;
	}

	@Test
	public void serverTimeZoneIsSaved() throws Exception {
		var builder = ftpBuilder();
		builder.setServerTimeZone("America/New_York");
		var description = builder.build();
		assertEquals(description, saveAndLoad(description));
	}

	@Test
	public void noServerTimeZoneByDefault() throws Exception {
		assertEquals(Optional.empty(), saveAndLoad(ftpBuilder().build()).getServerTimeZone());
	}
}
