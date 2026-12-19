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

import java.io.IOException;

import jakarta.inject.Inject;

import org.apache.commons.vfs2.FileName;
import org.apache.commons.vfs2.FileObject;
import org.apache.commons.vfs2.provider.UriParser;
import org.apache.commons.vfs2.provider.ftp.FtpFileSystem;

import com.google.inject.assistedinject.Assisted;

import net.sourceforge.fullsync.ConnectionDescription;
import net.sourceforge.fullsync.FileSystemException;
import net.sourceforge.fullsync.impl.CommonsVfsConnection;

public class FTPFileSystemConnection extends CommonsVfsConnection {
	private static final String MDTM_FEATURE = "MDTM"; //$NON-NLS-1$

	@Inject
	public FTPFileSystemConnection(@Assisted ConnectionDescription connectionDescription, @Assisted boolean interactive)
		throws FileSystemException {
		super(connectionDescription, new FTPAuthenticationProvider());
	}

	/**
	 * MDTM reports UTC and is exact to the second, directory listings only have local times of the server. The option of
	 * Commons VFS to send MDTM isn't used, it never returns the client and so opens a new connection for every file:
	 * https://github.com/apache/commons-vfs/blob/rel/commons-vfs-2.10.0/commons-vfs2/src/main/java/org/apache/commons/vfs2/provider/ftp/FtpFileObject.java#L556-L572
	 */
	@Override
	protected long getLastModified(final FileObject file) throws org.apache.commons.vfs2.FileSystemException {
		var listingTime = super.getLastModified(file);
		if (file.getFileSystem() instanceof FtpFileSystem fileSystem) {
			return getLastModified(fileSystem, file.getName(), listingTime);
		}
		return listingTime;
	}

	static long getLastModified(final FtpFileSystem fileSystem, final FileName file, final long listingTime)
		throws org.apache.commons.vfs2.FileSystemException {
		var client = fileSystem.getClient();
		try {
			if (client.hasFeature(MDTM_FEATURE)) {
				var path = UriParser.decode(fileSystem.getRootName().getRelativeName(file));
				return client.mdtmInstant(path).toEpochMilli();
			}
			return listingTime;
		}
		catch (NullPointerException e) {
			// Commons VFS doesn't expect the server to reject MDTM for a file:
			// https://github.com/apache/commons-vfs/blob/rel/commons-vfs-2.10.0/commons-vfs2/src/main/java/org/apache/commons/vfs2/provider/ftp/FTPClientWrapper.java#L264-L271
			return listingTime;
		}
		catch (IOException e) {
			throw new org.apache.commons.vfs2.FileSystemException(e);
		}
		finally {
			fileSystem.putClient(client);
		}
	}
}
