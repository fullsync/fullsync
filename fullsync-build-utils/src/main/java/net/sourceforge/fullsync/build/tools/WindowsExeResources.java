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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Gives a Windows executable an icon and version information, on any operating system.
 *
 * The resources the executable already has are kept. All of them are written into a new section at the end of the
 * file, so nothing else in the executable has to move.
 */
public class WindowsExeResources {
	static final int RT_ICON = 3;
	static final int RT_GROUP_ICON = 14;
	static final int RT_VERSION = 16;
	static final int LANGUAGE_EN_US = 0x0409;
	/** every part of a version is stored in 16 bits. */
	private static final Pattern VERSION_PATTERN = Pattern.compile("(\\d{1,4})(?:\\.(\\d{1,4}))?(?:\\.(\\d{1,4}))?(?:\\.(\\d{1,4}))?");
	private static final int CODEPAGE_UNICODE = 0x04B0;

	private static final int PE_HEADER_POINTER = 0x3C;
	private static final int PE_SIGNATURE = 0x00004550;
	private static final int PE32_PLUS = 0x20B;
	private static final int COFF_HEADER_SIZE = 20;
	private static final int SECTION_HEADER_SIZE = 40;
	private static final int RESOURCE_DATA_DIRECTORY = 2;
	private static final int SECURITY_DATA_DIRECTORY = 4;
	private static final int SECTION_INITIALIZED_DATA_READ = 0x40000040;
	private static final int SUBDIRECTORY = 0x80000000;
	private static final int DIRECTORY_HEADER_SIZE = 16;
	private static final int DIRECTORY_ENTRY_SIZE = 8;
	private static final int DATA_ENTRY_SIZE = 16;

	private static final int ICO_HEADER_SIZE = 6;
	private static final int ICO_ENTRY_SIZE = 16;
	/** the part of an icon directory entry that is the same in a file and in a resource. */
	private static final int ICO_ENTRY_SHARED_SIZE = 12;

	/** type, name, language, data. */
	private final Map<Integer, Map<Integer, Map<Integer, byte[]>>> resources = new TreeMap<>();
	private final ByteBuffer exe;
	private final int coffHeader;
	private final int optionalHeader;
	private final int dataDirectories;
	private final int sectionTable;
	private final int sectionCount;

	private static void usage() {
		System.out.println("Usage: --exe source.exe --output target.exe --icon icon.ico --version version [--string name=value]...");
		System.out.println("  --exe ....... executable to read");
		System.out.println("  --output .... executable to write");
		System.out.println("  --icon ...... icon to add");
		System.out.println("  --version ... file and product version, up to four numbers separated by dots");
		System.out.println("  --string .... entry of the version information, e.g. FileDescription=FullSync");
	}

	public static void main(String[] args) throws IOException {
		Path source = null;
		Path target = null;
		Path icon = null;
		String version = null;
		Map<String, String> strings = new LinkedHashMap<>();
		for (var i = 0; (i + 1) < args.length; i += 2) {
			var value = args[i + 1];
			switch (args[i]) {
				case "--exe" -> source = Path.of(value);
				case "--output" -> target = Path.of(value);
				case "--icon" -> icon = Path.of(value);
				case "--version" -> version = value;
				case "--string" -> {
					var separator = value.indexOf('=');
					strings.put(value.substring(0, separator), value.substring(separator + 1));
				}
				default -> {
					System.err.printf("Error: unknown argument '%s'%n", args[i]);
					usage();
					System.exit(1);
				}
			}
		}
		if (((args.length % 2) > 0) || (null == source) || (null == target) || (null == icon) || (null == version)) {
			System.err.println("Error: an argument or its parameter is missing");
			usage();
			System.exit(1);
		}
		var resources = new WindowsExeResources(Files.readAllBytes(source));
		resources.setIcon(Files.readAllBytes(icon));
		resources.setVersion(version, strings);
		Files.write(target, resources.build());
	}

	public WindowsExeResources(byte[] executable) {
		exe = ByteBuffer.wrap(executable).order(ByteOrder.LITTLE_ENDIAN);
		var peHeader = exe.getInt(PE_HEADER_POINTER);
		if (PE_SIGNATURE != exe.getInt(peHeader)) {
			throw new IllegalArgumentException("not a Windows executable");
		}
		coffHeader = peHeader + 4;
		optionalHeader = coffHeader + COFF_HEADER_SIZE;
		if (PE32_PLUS != Short.toUnsignedInt(exe.getShort(optionalHeader))) {
			throw new IllegalArgumentException("only 64 bit executables are supported");
		}
		dataDirectories = optionalHeader + 112;
		sectionCount = Short.toUnsignedInt(exe.getShort(coffHeader + 2));
		sectionTable = optionalHeader + Short.toUnsignedInt(exe.getShort(coffHeader + 16));
		if (0 != exe.getInt(dataDirectories + (SECURITY_DATA_DIRECTORY * 8))) {
			throw new IllegalArgumentException("the executable is signed, changing it would break the signature");
		}
		var resourceRva = exe.getInt(dataDirectories + (RESOURCE_DATA_DIRECTORY * 8));
		if (0 != resourceRva) {
			readDirectory(fileOffset(resourceRva), 0, new int[3], 0);
		}
	}

	private int fileOffset(int rva) {
		for (var i = 0; i < sectionCount; i++) {
			var section = sectionTable + (i * SECTION_HEADER_SIZE);
			var virtualAddress = exe.getInt(section + 12);
			var rawSize = exe.getInt(section + 16);
			if ((rva >= virtualAddress) && (rva < (virtualAddress + rawSize))) {
				return exe.getInt(section + 20) + (rva - virtualAddress);
			}
		}
		throw new IllegalArgumentException("address %x is not part of any section".formatted(rva));
	}

	private void readDirectory(int base, int offset, int[] path, int level) {
		var directory = base + offset;
		if (0 != exe.getShort(directory + 12)) {
			throw new IllegalArgumentException("resources with names instead of numbers are not supported");
		}
		var entries = Short.toUnsignedInt(exe.getShort(directory + 14));
		for (var i = 0; i < entries; i++) {
			var entry = directory + DIRECTORY_HEADER_SIZE + (i * DIRECTORY_ENTRY_SIZE);
			path[level] = exe.getInt(entry);
			var target = exe.getInt(entry + 4);
			if (0 != (target & SUBDIRECTORY)) {
				readDirectory(base, target & ~SUBDIRECTORY, path, level + 1);
			}
			else {
				var data = new byte[exe.getInt(base + target + 4)];
				exe.get(fileOffset(exe.getInt(base + target)), data);
				put(path[0], path[1], path[2], data);
			}
		}
	}

	private void put(int type, int name, int language, byte[] data) {
		resources.computeIfAbsent(type, t -> new TreeMap<>()).computeIfAbsent(name, n -> new TreeMap<>()).put(language, data);
	}

	/**
	 * @return the data of a resource, null if the executable doesn't have it
	 */
	byte[] get(int type, int name, int language) {
		return resources.getOrDefault(type, Map.of()).getOrDefault(name, Map.of()).get(language);
	}

	/**
	 * @param ico
	 *            content of an .ico file
	 */
	public void setIcon(byte[] ico) {
		resources.remove(RT_ICON);
		resources.remove(RT_GROUP_ICON);
		var icon = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN);
		var images = Short.toUnsignedInt(icon.getShort(4));
		var group = ByteBuffer.allocate(ICO_HEADER_SIZE + (images * (ICO_ENTRY_SHARED_SIZE + 2))).order(ByteOrder.LITTLE_ENDIAN);
		group.put(ico, 0, ICO_HEADER_SIZE);
		for (var i = 0; i < images; i++) {
			var entry = ICO_HEADER_SIZE + (i * ICO_ENTRY_SIZE);
			var image = new byte[icon.getInt(entry + 8)];
			icon.get(icon.getInt(entry + ICO_ENTRY_SHARED_SIZE), image);
			var id = i + 1;
			put(RT_ICON, id, LANGUAGE_EN_US, image);
			group.put(ico, entry, ICO_ENTRY_SHARED_SIZE);
			group.putShort((short) id);
		}
		put(RT_GROUP_ICON, 1, LANGUAGE_EN_US, group.array());
	}

	/**
	 * @param version
	 *            up to four numbers separated by dots, anything after them is ignored
	 * @param strings
	 *            entries of the string table, e.g. FileDescription
	 */
	public void setVersion(String version, Map<String, String> strings) {
		var numbers = new int[4];
		var matcher = VERSION_PATTERN.matcher(version);
		if (!matcher.lookingAt()) {
			throw new IllegalArgumentException("'%s' does not start with a version number".formatted(version));
		}
		for (var i = 0; i < numbers.length; i++) {
			var number = matcher.group(i + 1);
			numbers[i] = null == number ? 0 : Integer.parseInt(number);
		}
		var fixed = ByteBuffer.allocate(52).order(ByteOrder.LITTLE_ENDIAN);
		fixed.putInt(0xFEEF04BD); // signature
		fixed.putInt(0x00010000); // version of this structure
		for (var i = 0; i < 2; i++) { // file version, product version
			fixed.putInt((numbers[0] << 16) | numbers[1]);
			fixed.putInt((numbers[2] << 16) | numbers[3]);
		}
		fixed.putInt(0x3F); // mask of the valid flags
		fixed.putInt(0); // flags
		fixed.putInt(0x00040004); // made for Windows NT
		fixed.putInt(1); // an application
		// subtype and date stay zero

		var table = new ByteArrayOutputStream();
		strings.forEach((key, value) -> {
			var text = (value + '\0').getBytes(StandardCharsets.UTF_16LE);
			table.writeBytes(versionNode(key, true, text.length / 2, text));
		});
		var language = "%04X%04X".formatted(LANGUAGE_EN_US, CODEPAGE_UNICODE);
		var stringFileInfo = versionNode("StringFileInfo", true, 0, versionNode(language, true, 0, table.toByteArray()));
		var translation = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
		translation.putShort((short) LANGUAGE_EN_US).putShort((short) CODEPAGE_UNICODE);
		var varFileInfo = versionNode("VarFileInfo", true, 0, versionNode("Translation", false, 4, translation.array()));

		var children = new ByteArrayOutputStream();
		children.writeBytes(fixed.array());
		children.writeBytes(stringFileInfo);
		children.writeBytes(varFileInfo);
		resources.remove(RT_VERSION);
		put(RT_VERSION, 1, LANGUAGE_EN_US, versionNode("VS_VERSION_INFO", false, fixed.capacity(), children.toByteArray()));
	}

	/** every node of the version information is a length, the length of its value, a type and a name, padded to four bytes. */
	private static byte[] versionNode(String key, boolean text, int valueLength, byte[] content) {
		var name = (key + '\0').getBytes(StandardCharsets.UTF_16LE);
		var header = align(6 + name.length, 4);
		var length = header + content.length;
		var node = ByteBuffer.allocate(align(length, 4)).order(ByteOrder.LITTLE_ENDIAN);
		node.putShort((short) length);
		node.putShort((short) valueLength);
		node.putShort((short) (text ? 1 : 0));
		node.put(name);
		node.put(header, content);
		return node.array();
	}

	private static int align(int value, int alignment) {
		return ((value + alignment) - 1) / alignment * alignment;
	}

	/**
	 * @return the executable with a new resource section
	 */
	public byte[] build() {
		var firstSectionData = Integer.MAX_VALUE;
		var endOfSections = 0;
		for (var i = 0; i < sectionCount; i++) {
			var section = sectionTable + (i * SECTION_HEADER_SIZE);
			if (0 != exe.getInt(section + 20)) {
				firstSectionData = Math.min(firstSectionData, exe.getInt(section + 20));
				endOfSections = Math.max(endOfSections, exe.getInt(section + 20) + exe.getInt(section + 16));
			}
		}
		var newSectionHeader = sectionTable + (sectionCount * SECTION_HEADER_SIZE);
		if ((newSectionHeader + SECTION_HEADER_SIZE) > firstSectionData) {
			throw new IllegalArgumentException("no room for another section header");
		}
		if (endOfSections != exe.capacity()) {
			throw new IllegalArgumentException("the executable has data after its last section");
		}
		var sectionAlignment = exe.getInt(optionalHeader + 32);
		var fileAlignment = exe.getInt(optionalHeader + 36);
		var virtualAddress = exe.getInt(optionalHeader + 56); // size of the image: the first free address
		var section = resourceSection(virtualAddress);
		var rawSize = align(section.length, fileAlignment);
		var rawPointer = align(exe.capacity(), fileAlignment);

		var result = ByteBuffer.allocate(rawPointer + rawSize).order(ByteOrder.LITTLE_ENDIAN);
		result.put(0, exe, 0, exe.capacity());
		result.put(rawPointer, section);
		result.putShort(coffHeader + 2, (short) (sectionCount + 1));
		result.putInt(optionalHeader + 8, exe.getInt(optionalHeader + 8) + rawSize); // size of initialized data
		result.putInt(optionalHeader + 56, align(virtualAddress + section.length, sectionAlignment));
		result.putInt(dataDirectories + (RESOURCE_DATA_DIRECTORY * 8), virtualAddress);
		result.putInt(dataDirectories + (RESOURCE_DATA_DIRECTORY * 8) + 4, section.length);
		result.put(newSectionHeader, ".rsrc\0\0\0".getBytes(StandardCharsets.US_ASCII));
		result.putInt(newSectionHeader + 8, section.length);
		result.putInt(newSectionHeader + 12, virtualAddress);
		result.putInt(newSectionHeader + 16, rawSize);
		result.putInt(newSectionHeader + 20, rawPointer);
		result.putInt(newSectionHeader + 36, SECTION_INITIALIZED_DATA_READ);
		// the section that held the resources until now is not a resource section anymore
		for (var i = 0; i < sectionCount; i++) {
			var header = sectionTable + (i * SECTION_HEADER_SIZE);
			if (exe.getInt(header + 12) == exe.getInt(dataDirectories + (RESOURCE_DATA_DIRECTORY * 8))) {
				result.put(header, ".rsrc0\0\0".getBytes(StandardCharsets.US_ASCII));
			}
		}
		return result.array();
	}

	/** all directories come first, then the descriptions of the data, then the data itself. */
	private byte[] resourceSection(int virtualAddress) {
		var directories = DIRECTORY_HEADER_SIZE + (resources.size() * DIRECTORY_ENTRY_SIZE);
		var dataEntries = 0;
		var dataSize = 0;
		for (var names : resources.values()) {
			directories += DIRECTORY_HEADER_SIZE + (names.size() * DIRECTORY_ENTRY_SIZE);
			for (var languages : names.values()) {
				directories += DIRECTORY_HEADER_SIZE + (languages.size() * DIRECTORY_ENTRY_SIZE);
				dataEntries += languages.size();
				for (var data : languages.values()) {
					dataSize += align(data.length, 8);
				}
			}
		}
		var section = ByteBuffer.allocate(directories + (dataEntries * DATA_ENTRY_SIZE) + dataSize).order(ByteOrder.LITTLE_ENDIAN);
		var nextDirectory = DIRECTORY_HEADER_SIZE + (resources.size() * DIRECTORY_ENTRY_SIZE);
		var nextDataEntry = directories;
		var nextData = directories + (dataEntries * DATA_ENTRY_SIZE);

		var typeEntry = directoryHeader(section, 0, resources.size());
		for (var type : resources.entrySet()) {
			section.putInt(typeEntry, type.getKey());
			section.putInt(typeEntry + 4, nextDirectory | SUBDIRECTORY);
			typeEntry += DIRECTORY_ENTRY_SIZE;
			var names = type.getValue();
			var nameEntry = directoryHeader(section, nextDirectory, names.size());
			nextDirectory += DIRECTORY_HEADER_SIZE + (names.size() * DIRECTORY_ENTRY_SIZE);
			for (var name : names.entrySet()) {
				section.putInt(nameEntry, name.getKey());
				section.putInt(nameEntry + 4, nextDirectory | SUBDIRECTORY);
				nameEntry += DIRECTORY_ENTRY_SIZE;
				var languages = name.getValue();
				var languageEntry = directoryHeader(section, nextDirectory, languages.size());
				nextDirectory += DIRECTORY_HEADER_SIZE + (languages.size() * DIRECTORY_ENTRY_SIZE);
				for (var language : languages.entrySet()) {
					var data = language.getValue();
					section.putInt(languageEntry, language.getKey());
					section.putInt(languageEntry + 4, nextDataEntry);
					languageEntry += DIRECTORY_ENTRY_SIZE;
					section.putInt(nextDataEntry, virtualAddress + nextData);
					section.putInt(nextDataEntry + 4, data.length);
					nextDataEntry += DATA_ENTRY_SIZE;
					section.put(nextData, data);
					nextData += align(data.length, 8);
				}
			}
		}
		return section.array();
	}

	/**
	 * @return where the first entry of the directory goes
	 */
	private static int directoryHeader(ByteBuffer section, int offset, int entries) {
		section.putShort(offset + 14, (short) entries); // all entries are identified by a number
		return offset + DIRECTORY_HEADER_SIZE;
	}
}
