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
package net.sourceforge.fullsync.build.tools;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class WindowsExeResourcesTest {
	private static final int RT_MANIFEST = 24;
	private static final int PE_HEADER = 0x40;
	private static final int COFF_HEADER = PE_HEADER + 4;
	private static final int OPTIONAL_HEADER = COFF_HEADER + 20;
	private static final int OPTIONAL_HEADER_SIZE = 240;
	private static final int DATA_DIRECTORIES = OPTIONAL_HEADER + 112;
	private static final int SECTION_TABLE = OPTIONAL_HEADER + OPTIONAL_HEADER_SIZE;
	private static final int SECTION_ALIGNMENT = 0x1000;
	private static final int FILE_ALIGNMENT = 0x200;
	private static final int SECTION_ADDRESS = 0x1000;
	private static final int SIZE_OF_IMAGE = 0x2000;
	private static final byte[] MANIFEST = "<assembly/>".getBytes(StandardCharsets.UTF_8);
	private static final byte[] SMALL_IMAGE = {
		1,
		2,
		3
	};
	private static final byte[] LARGE_IMAGE = {
		4,
		5,
		6,
		7,
		8
	};

	/** the smallest thing that has the structure of a 64 bit executable: one section holding a manifest. */
	private static ByteBuffer executable() {
		var exe = ByteBuffer.allocate(2 * FILE_ALIGNMENT).order(ByteOrder.LITTLE_ENDIAN);
		exe.putInt(0x3C, PE_HEADER);
		exe.putInt(PE_HEADER, 0x00004550);
		exe.putShort(COFF_HEADER, (short) 0x8664);
		exe.putShort(COFF_HEADER + 2, (short) 1); // sections
		exe.putShort(COFF_HEADER + 16, (short) OPTIONAL_HEADER_SIZE);
		exe.putShort(OPTIONAL_HEADER, (short) 0x20B);
		exe.putInt(OPTIONAL_HEADER + 8, FILE_ALIGNMENT); // size of initialized data
		exe.putInt(OPTIONAL_HEADER + 32, SECTION_ALIGNMENT);
		exe.putInt(OPTIONAL_HEADER + 36, FILE_ALIGNMENT);
		exe.putInt(OPTIONAL_HEADER + 56, SIZE_OF_IMAGE);
		exe.putInt(OPTIONAL_HEADER + 108, 16); // data directories
		exe.putInt(DATA_DIRECTORIES + 16, SECTION_ADDRESS);
		exe.putInt(DATA_DIRECTORIES + 20, FILE_ALIGNMENT);
		exe.put(SECTION_TABLE, ".rsrc".getBytes(StandardCharsets.US_ASCII));
		exe.putInt(SECTION_TABLE + 8, FILE_ALIGNMENT);
		exe.putInt(SECTION_TABLE + 12, SECTION_ADDRESS);
		exe.putInt(SECTION_TABLE + 16, FILE_ALIGNMENT);
		exe.putInt(SECTION_TABLE + 20, FILE_ALIGNMENT);

		// three directories with one entry each lead to the description of the data
		var section = FILE_ALIGNMENT;
		int[] ids = {
			RT_MANIFEST,
			1,
			WindowsExeResources.LANGUAGE_EN_US
		};
		for (var level = 0; level < ids.length; level++) {
			var directory = section + (level * 24);
			exe.putShort(directory + 14, (short) 1);
			exe.putInt(directory + 16, ids[level]);
			exe.putInt(directory + 20, level < 2 ? ((level + 1) * 24) | 0x80000000 : 72);
		}
		exe.putInt(section + 72, SECTION_ADDRESS + 88);
		exe.putInt(section + 76, MANIFEST.length);
		exe.put(section + 88, MANIFEST);
		return exe;
	}

	private static byte[] icon() {
		byte[][] images = {
			SMALL_IMAGE,
			LARGE_IMAGE
		};
		var ico = ByteBuffer.allocate(6 + (16 * images.length) + SMALL_IMAGE.length + LARGE_IMAGE.length).order(ByteOrder.LITTLE_ENDIAN);
		ico.putShort(2, (short) 1);
		ico.putShort(4, (short) images.length);
		var offset = 6 + (16 * images.length);
		for (var i = 0; i < images.length; i++) {
			var entry = 6 + (16 * i);
			ico.put(entry, (byte) (16 * (i + 1))); // width
			ico.putInt(entry + 8, images[i].length);
			ico.putInt(entry + 12, offset);
			ico.put(offset, images[i]);
			offset += images[i].length;
		}
		return ico.array();
	}

	private static WindowsExeResources patched() {
		var resources = new WindowsExeResources(executable().array());
		resources.setIcon(icon());
		resources.setVersion("1.2.3", Map.of("ProductName", "Example"));
		return resources;
	}

	private static boolean contains(byte[] data, byte[] part) {
		for (var i = 0; i <= (data.length - part.length); i++) {
			if (Arrays.equals(data, i, i + part.length, part, 0, part.length)) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void readsExistingResources() {
		var resources = new WindowsExeResources(executable().array());
		assertArrayEquals(MANIFEST, resources.get(RT_MANIFEST, 1, WindowsExeResources.LANGUAGE_EN_US));
		assertNull(resources.get(WindowsExeResources.RT_VERSION, 1, WindowsExeResources.LANGUAGE_EN_US));
	}

	@Test
	public void resultKeepsExistingResources() {
		var result = new WindowsExeResources(patched().build());
		assertArrayEquals(MANIFEST, result.get(RT_MANIFEST, 1, WindowsExeResources.LANGUAGE_EN_US));
	}

	@Test
	public void resultHasEveryImageOfTheIcon() {
		var result = new WindowsExeResources(patched().build());
		assertArrayEquals(SMALL_IMAGE, result.get(WindowsExeResources.RT_ICON, 1, WindowsExeResources.LANGUAGE_EN_US));
		assertArrayEquals(LARGE_IMAGE, result.get(WindowsExeResources.RT_ICON, 2, WindowsExeResources.LANGUAGE_EN_US));
		var group = ByteBuffer.wrap(result.get(WindowsExeResources.RT_GROUP_ICON, 1, WindowsExeResources.LANGUAGE_EN_US))
			.order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(2, group.getShort(4));
		assertEquals(32, group.get(6 + 14)); // width of the second image
		assertEquals(LARGE_IMAGE.length, group.getInt(6 + 14 + 8));
		assertEquals(2, group.getShort(6 + 14 + 12)); // name of the second image
	}

	@Test
	public void resultHasVersionInformation() {
		var result = new WindowsExeResources(patched().build());
		var data = result.get(WindowsExeResources.RT_VERSION, 1, WindowsExeResources.LANGUAGE_EN_US);
		var version = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(data.length, version.getShort(0));
		assertEquals(52, version.getShort(2));
		var fixed = 40; // after the lengths, the type and the name "VS_VERSION_INFO"
		assertEquals(0xFEEF04BD, version.getInt(fixed));
		assertEquals((1 << 16) | 2, version.getInt(fixed + 8));
		assertEquals(3 << 16, version.getInt(fixed + 12));
		assertEquals((1 << 16) | 2, version.getInt(fixed + 16));
		// the value starts at the next multiple of four bytes after the name
		assertTrue(contains(data, "ProductName\0\0Example\0".getBytes(StandardCharsets.UTF_16LE)));
		assertTrue(contains(data, "040904B0".getBytes(StandardCharsets.UTF_16LE)));
	}

	@Test
	public void resultHasOneMoreSectionAtTheEnd() {
		var result = ByteBuffer.wrap(patched().build()).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(2, result.getShort(COFF_HEADER + 2));
		var section = SECTION_TABLE + 40;
		assertEquals(SIZE_OF_IMAGE, result.getInt(section + 12));
		assertEquals(2 * FILE_ALIGNMENT, result.getInt(section + 20));
		assertEquals(result.capacity(), result.getInt(section + 20) + result.getInt(section + 16));
		assertEquals(0, result.capacity() % FILE_ALIGNMENT);
		assertEquals(SIZE_OF_IMAGE, result.getInt(DATA_DIRECTORIES + 16));
		assertEquals(result.getInt(section + 8), result.getInt(DATA_DIRECTORIES + 20));
		assertEquals(SIZE_OF_IMAGE + SECTION_ALIGNMENT, result.getInt(OPTIONAL_HEADER + 56));
		assertEquals(FILE_ALIGNMENT + result.getInt(section + 16), result.getInt(OPTIONAL_HEADER + 8));
	}

	@Test
	public void resultOnlyDiffersInHeadersAndTheNewSection() {
		var original = executable().array();
		var result = patched().build();
		assertArrayEquals(Arrays.copyOfRange(original, FILE_ALIGNMENT, original.length),
			Arrays.copyOfRange(result, FILE_ALIGNMENT, original.length));
	}

	@Test
	public void patchingTwiceReplacesIconAndVersion() {
		var again = new WindowsExeResources(patched().build());
		again.setIcon(icon());
		again.setVersion("4.5", Map.of());
		var result = new WindowsExeResources(again.build());
		assertNull(result.get(WindowsExeResources.RT_ICON, 3, WindowsExeResources.LANGUAGE_EN_US));
		var version = ByteBuffer.wrap(result.get(WindowsExeResources.RT_VERSION, 1, WindowsExeResources.LANGUAGE_EN_US))
			.order(ByteOrder.LITTLE_ENDIAN);
		assertEquals((4 << 16) | 5, version.getInt(40 + 8));
	}

	@Test
	public void versionSuffixIsIgnored() {
		var resources = new WindowsExeResources(executable().array());
		resources.setVersion("1.2.3.4-SNAPSHOT", Map.of());
		var version = ByteBuffer.wrap(resources.get(WindowsExeResources.RT_VERSION, 1, WindowsExeResources.LANGUAGE_EN_US))
			.order(ByteOrder.LITTLE_ENDIAN);
		assertEquals((3 << 16) | 4, version.getInt(40 + 12));
	}

	@Test
	public void versionWithoutNumberIsRejected() {
		var resources = new WindowsExeResources(executable().array());
		assertThrows(IllegalArgumentException.class, () -> resources.setVersion("unknown", Map.of()));
	}

	@Test
	public void otherFilesAreRejected() {
		var exe = executable();
		exe.putInt(PE_HEADER, 0);
		assertThrows(IllegalArgumentException.class, () -> new WindowsExeResources(exe.array()));
	}

	@Test
	public void executablesFor32BitAreRejected() {
		var exe = executable();
		exe.putShort(OPTIONAL_HEADER, (short) 0x10B);
		assertThrows(IllegalArgumentException.class, () -> new WindowsExeResources(exe.array()));
	}

	@Test
	public void signedExecutablesAreRejected() {
		var exe = executable();
		exe.putInt(DATA_DIRECTORIES + 32, 2 * FILE_ALIGNMENT);
		assertThrows(IllegalArgumentException.class, () -> new WindowsExeResources(exe.array()));
	}

	@Test
	public void namedResourcesAreRejected() {
		var exe = executable();
		exe.putShort(FILE_ALIGNMENT + 12, (short) 1);
		assertThrows(IllegalArgumentException.class, () -> new WindowsExeResources(exe.array()));
	}

	@Test
	public void resourcesOutsideOfAllSectionsAreRejected() {
		var exe = executable();
		exe.putInt(FILE_ALIGNMENT + 72, 4 * SECTION_ADDRESS);
		assertThrows(IllegalArgumentException.class, () -> new WindowsExeResources(exe.array()));
	}

	@Test
	public void dataAfterTheLastSectionIsRejected() {
		var exe = Arrays.copyOf(executable().array(), 3 * FILE_ALIGNMENT);
		var resources = new WindowsExeResources(exe);
		assertThrows(IllegalArgumentException.class, resources::build);
	}

	@Test
	public void fullSectionTableIsRejected() {
		var exe = executable();
		exe.putInt(SECTION_TABLE + 20, SECTION_TABLE + 40 + 8); // the data of the section starts right after its header
		var resources = new WindowsExeResources(exe.array());
		assertThrows(IllegalArgumentException.class, resources::build);
	}

	@Test
	public void executableWithoutResourcesGetsThem() {
		var exe = executable();
		exe.putInt(DATA_DIRECTORIES + 16, 0);
		var resources = new WindowsExeResources(exe.array());
		resources.setIcon(icon());
		var result = new WindowsExeResources(resources.build());
		assertNull(result.get(RT_MANIFEST, 1, WindowsExeResources.LANGUAGE_EN_US));
		assertArrayEquals(SMALL_IMAGE, result.get(WindowsExeResources.RT_ICON, 1, WindowsExeResources.LANGUAGE_EN_US));
	}

	@Test
	public void mainWritesThePatchedExecutable(@TempDir Path directory) throws IOException {
		var source = Files.write(directory.resolve("source.exe"), executable().array());
		var icon = Files.write(directory.resolve("icon.ico"), icon());
		var target = directory.resolve("target.exe");
		WindowsExeResources.main(new String[] {
			"--exe",
			source.toString(),
			"--output",
			target.toString(),
			"--icon",
			icon.toString(),
			"--version",
			"1.2.3",
			"--string",
			"ProductName=Example"
		});
		assertArrayEquals(patched().build(), Files.readAllBytes(target));
	}
}
