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

import org.apache.commons.net.ftp.FTPClientConfig;
import org.apache.commons.net.ftp.FTPFileEntryParser;
import org.apache.commons.net.ftp.parser.DefaultFTPFileEntryParserFactory;
import org.apache.commons.net.ftp.parser.FTPFileEntryParserFactory;

/**
 * Parses the times in directory listings in the time zone of the server while keeping the detection of the listing format.
 * Commons VFS only passes a server time zone on together with a fixed listing format.
 */
record ServerTimeZoneParserFactory(String serverTimeZoneId) implements FTPFileEntryParserFactory {
	private static final FTPFileEntryParserFactory DEFAULT_FACTORY = new DefaultFTPFileEntryParserFactory();

	@Override
	public FTPFileEntryParser createFileEntryParser(String key) {
		return createFileEntryParser(new FTPClientConfig(key));
	}

	@Override
	public FTPFileEntryParser createFileEntryParser(FTPClientConfig config) {
		config.setServerTimeZoneId(serverTimeZoneId);
		return DEFAULT_FACTORY.createFileEntryParser(config);
	}
}
