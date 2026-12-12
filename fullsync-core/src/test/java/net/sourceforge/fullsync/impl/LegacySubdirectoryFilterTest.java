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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.common.eventbus.EventBus;

import net.sourceforge.fullsync.rules.filefilter.TestNode;

/**
 * profile-1_1-subdirectory-filter.xml was written by FullSync 0.10.4, where the path of every node started with "./":
 * the main filter excludes files named main.tmp, the filter of the subdirectory dir/sub excludes files named secret.txt.
 */
public class LegacySubdirectoryFilterTest {
	private static final String LEGACY_PROFILES = "src/test/resources/profile-1_1-subdirectory-filter.xml";
	private static final String PROFILE_NAME = "0.10.4 subdirectory filter";
	private static final String FILTERED_DIRECTORY = "dir/sub";
	private XmlBackedProfileManager profileManager;
	@TempDir
	public File tmpDir;

	@BeforeEach
	public void beforeEach() {
		profileManager = new XmlBackedProfileManager(new EventBus());
		profileManager.setProfilesFileName(LEGACY_PROFILES);
		assertTrue(profileManager.loadProfiles(), "Load profiles written by 0.10.4");
	}

	private SimplifiedRuleSetDescriptor loadedRuleSet() {
		var profile = profileManager.getProfileByName(PROFILE_NAME);
		assertNotNull(profile, "Loaded profile '" + PROFILE_NAME + "'");
		return (SimplifiedRuleSetDescriptor) profile.getRuleSet();
	}

	private void assertSubdirectoryFilterApplied(SimplifiedRuleSetDescriptor descriptor) {
		var rules = descriptor.createRuleSet();
		var root = TestNode.root();
		var filtered = root;
		for (String name : FILTERED_DIRECTORY.split("/")) {
			filtered = filtered.createChildNode(name, true, true, 0, 0);
		}
		assertTrue(rules.isNodeIgnored(filtered.createChildNode("secret.txt", true, false, 0, 0)),
			"subdirectory filter excludes secret.txt");
		assertFalse(rules.isNodeIgnored(filtered.createChildNode("main.tmp", true, false, 0, 0)),
			"subdirectory filter replaces the main filter");
		assertTrue(rules.isNodeIgnored(root.createChildNode("main.tmp", true, false, 0, 0)), "main filter excludes main.tmp");
		assertFalse(rules.isNodeIgnored(root.createChildNode("secret.txt", true, false, 0, 0)), "main filter keeps secret.txt");
	}

	@Test
	public void subdirectoryFilterIsApplied() {
		assertSubdirectoryFilterApplied(loadedRuleSet());
	}

	@Test
	public void subdirectoryFilterIsKeyedByDisplayPath() {
		// the profile dialog finds the filter of a directory by its display path, and only saves the filters it found
		var paths = loadedRuleSet().getFileFilterTree().stream().map(Map.Entry::getKey).toList();
		assertEquals(List.of(FILTERED_DIRECTORY), paths);
	}

	@Test
	public void subdirectoryFilterSurvivesSaveAndLoad() {
		var savedFile = new File(tmpDir, "profiles.xml");
		profileManager.setProfilesFileName(savedFile.getAbsolutePath());
		profileManager.save();
		profileManager = new XmlBackedProfileManager(new EventBus());
		profileManager.setProfilesFileName(savedFile.getAbsolutePath());
		assertTrue(profileManager.loadProfiles(), "Load saved profiles");
		assertSubdirectoryFilterApplied(loadedRuleSet());
	}
}
