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

import org.apache.commons.vfs2.FileObject;
import org.apache.commons.vfs2.UserAuthenticationData;
import org.apache.commons.vfs2.VFS;
import org.apache.commons.vfs2.impl.DefaultFileSystemManager;
import org.apache.commons.vfs2.provider.smb.SmbFileName;
import org.apache.commons.vfs2.provider.smb.SmbFileProvider;
import org.apache.commons.vfs2.util.UserAuthenticatorUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.inject.assistedinject.Assisted;

import jcifs.smb.NtlmPasswordAuthentication;
import jcifs.smb.SmbFile;
import net.sourceforge.fullsync.ConnectionDescription;
import net.sourceforge.fullsync.FileSystemException;
import net.sourceforge.fullsync.impl.CommonsVfsConnection;

public class SmbFileSystemConnection extends CommonsVfsConnection {
	private static final Logger logger = LoggerFactory.getLogger(SmbFileSystemConnection.class);
	static {
		// even tough VFS-552 is fixed this si still needed
		// [VFS-552][sandbox] include vfs-providers.xml in JAR for dynamic registration of mime and smb providers.
		try {
			var fsm = VFS.getManager();
			if (!fsm.hasProvider("smb") && (fsm instanceof DefaultFileSystemManager dfsm)) { //$NON-NLS-1$
				dfsm.addProvider("smb", new SmbFileProvider()); //$NON-NLS-1$
			}
		}
		catch (org.apache.commons.vfs2.FileSystemException ex) {
			logger.warn("Failed to add SMB file system provider", ex); //$NON-NLS-1$
		}
	}

	@Inject
	public SmbFileSystemConnection(@Assisted ConnectionDescription connectionDescription, @Assisted boolean interactive)
		throws FileSystemException {
		super(connectionDescription, new SmbAuthProvider());
	}

	/**
	 * The VFS SMB provider can't set modification times, so this is done with jCIFS directly, connecting the same way
	 * the provider does. jCIFS reuses the session of the provider for equal credentials.
	 */
	@Override
	protected void setLastModifiedTime(final FileObject obj, final long lastModified) throws IOException {
		var name = (SmbFileName) obj.getName();
		UserAuthenticationData authData = null;
		try {
			authData = UserAuthenticatorUtils.authenticate(obj.getFileSystem().getFileSystemOptions(), SmbFileProvider.AUTHENTICATOR_TYPES);
			var auth = new NtlmPasswordAuthentication(getAuthData(authData, UserAuthenticationData.DOMAIN, name.getDomain()),
				getAuthData(authData, UserAuthenticationData.USERNAME, name.getUserName()),
				getAuthData(authData, UserAuthenticationData.PASSWORD, name.getPassword()));
			new SmbFile(name.getUriWithoutAuth(), auth).setLastModified(lastModified);
		}
		finally {
			UserAuthenticatorUtils.cleanup(authData);
		}
		// the provider caches the attributes
		obj.refresh();
	}

	private static String getAuthData(UserAuthenticationData authData, UserAuthenticationData.Type type, String fallback) {
		return UserAuthenticatorUtils.toString(UserAuthenticatorUtils.getData(authData, type, UserAuthenticatorUtils.toChar(fallback)));
	}
}
