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
package net.sourceforge.fullsync.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.StringJoiner;

import org.apache.commons.cli.MissingArgumentException;
import org.apache.commons.cli.ParseException;
import org.apache.commons.cli.UnrecognizedOptionException;
import org.junit.jupiter.api.Test;

public class MainCommandLineTest {
	private static final String FLAGS = "hvVmd";
	private static final String VALUES = "Pr";

	/**
	 * @return the recognized options in a fixed order, e.g. <code>-v -r=name [extra]</code>; repeated values and the arguments that are
	 *         not options are separated by a comma
	 */
	private static String parse(String... args) throws ParseException {
		var line = Main.parseCommandLine(args);
		var result = new StringJoiner(" ");
		for (char flag : FLAGS.toCharArray()) {
			if (line.hasOption(flag)) {
				result.add("-" + flag);
			}
		}
		for (char option : VALUES.toCharArray()) {
			if (line.hasOption(option)) {
				result.add("-" + option + "=" + String.join(",", line.getOptionValues(option)));
			}
		}
		if (!line.getArgList().isEmpty()) {
			result.add("[" + String.join(",", line.getArgList()) + "]");
		}
		return result.toString();
	}

	private static void assertUnrecognized(String... args) {
		assertThrows(UnrecognizedOptionException.class, () -> Main.parseCommandLine(args));
	}

	private static void assertMissingArgument(String... args) {
		assertThrows(MissingArgumentException.class, () -> Main.parseCommandLine(args));
	}

	@Test
	public void noArguments() throws ParseException {
		assertEquals("", parse());
	}

	@Test
	public void shortAndLongNames() throws ParseException {
		assertEquals("-h", parse("-h"));
		assertEquals("-h", parse("--help"));
		assertEquals("-v", parse("-v"));
		assertEquals("-v", parse("--verbose"));
		assertEquals("-V", parse("-V"));
		assertEquals("-V", parse("--version"));
		assertEquals("-m", parse("-m"));
		assertEquals("-m", parse("--minimized"));
		assertEquals("-d", parse("-d"));
		assertEquals("-d", parse("--daemon"));
		assertEquals("-r=name", parse("-r", "name"));
		assertEquals("-r=name", parse("--run", "name"));
		assertEquals("-P=file.xml", parse("-P", "file.xml"));
		assertEquals("-P=file.xml", parse("--profiles-file", "file.xml"));
	}

	@Test
	public void namesAreCaseSensitive() {
		assertUnrecognized("-H");
		assertUnrecognized("-R", "name");
		assertUnrecognized("--Help");
		assertUnrecognized("--RUN", "name");
	}

	@Test
	public void longNameWithSingleDash() throws ParseException {
		assertEquals("-h", parse("-help"));
		assertEquals("-r=name", parse("-run", "name"));
		assertEquals("-r=name", parse("-run=name"));
		assertEquals("-P=file.xml", parse("-profiles-file=file.xml"));
	}

	@Test
	public void valueAttachedToShortOption() throws ParseException {
		assertEquals("-r=name", parse("-rname"));
		assertEquals("-r=my profile", parse("-rmy profile"));
		assertEquals("-P=file.xml", parse("-Pfile.xml"));
		assertEquals("-r=d", parse("-rd"));
	}

	@Test
	public void valueAttachedToShortOptionMustNotContainEqualsSign() {
		assertUnrecognized("-ra=b");
		assertUnrecognized("-Pa=b.xml");
	}

	@Test
	public void valueAttachedToShortOptionMayBeStartOfLongName() throws ParseException {
		assertEquals("-r=u", parse("-ru"));
		assertEquals("-r=u [name]", parse("-ru", "name"));
	}

	@Test
	public void valueSeparatedByEqualsSign() throws ParseException {
		assertEquals("-r=name", parse("--run=name"));
		assertEquals("-r=my profile", parse("--run=my profile"));
		assertEquals("-r=a=b", parse("--run=a=b"));
		assertEquals("-r=", parse("--run="));
		assertEquals("-P=file.xml", parse("--profiles-file=file.xml"));
		assertEquals("-r=name", parse("-r=name"));
		assertEquals("-P=file.xml", parse("-P=file.xml"));
	}

	@Test
	public void equalsSignInSeparateValueIsKept() throws ParseException {
		assertEquals("-r=a=b", parse("-r", "a=b"));
		assertEquals("-r==name", parse("-r", "=name"));
	}

	@Test
	public void flagsDoNotTakeValue() {
		assertUnrecognized("--verbose=1");
		assertUnrecognized("--daemon=yes");
		assertUnrecognized("-v=1");
	}

	@Test
	public void combinedShortOptions() throws ParseException {
		assertEquals("-v -d", parse("-vd"));
		assertEquals("-v -m -d", parse("-dmv"));
		assertEquals("-v -r=name", parse("-vr", "name"));
		assertEquals("-v -r=name", parse("-vrname"));
		assertEquals("-v -d -P=file.xml -r=name", parse("-dvP", "file.xml", "-r", "name"));
		assertEquals("-v", parse("-vv"));
	}

	@Test
	public void combinedShortOptionsEndAtFirstOptionWithValue() throws ParseException {
		assertEquals("-r=v [name]", parse("-rv", "name"));
	}

	@Test
	public void combinedShortOptionsRejectUnknownOption() {
		assertUnrecognized("-vx");
		assertUnrecognized("-xv");
		assertUnrecognized("-vr=name");
	}

	@Test
	public void abbreviatedLongNamesAreRejected() {
		assertUnrecognized("--he");
		assertUnrecognized("--h");
		assertUnrecognized("--v");
		assertUnrecognized("--ver");
		assertUnrecognized("--verb");
		assertUnrecognized("--vers");
		assertUnrecognized("--min");
		assertUnrecognized("--dae");
		assertUnrecognized("--r", "name");
		assertUnrecognized("--ru", "name");
		assertUnrecognized("--ru=name");
		assertUnrecognized("--prof", "file.xml");
		assertUnrecognized("--p=file.xml");
	}

	@Test
	public void abbreviatedLongNamesWithSingleDashAreRejected() {
		assertUnrecognized("-he");
		assertUnrecognized("-ve");
		assertUnrecognized("-verb");
		assertUnrecognized("-vers");
		assertUnrecognized("-mi");
	}

	@Test
	public void shortNameWithDoubleDash() {
		assertUnrecognized("--V");
		assertUnrecognized("--P", "file.xml");
	}

	@Test
	public void doubleDashEndsOptions() throws ParseException {
		assertEquals("", parse("--"));
		assertEquals("[-v]", parse("--", "-v"));
		assertEquals("-v [-d]", parse("-v", "--", "-d"));
		assertEquals("-r=name [-v]", parse("-r", "name", "--", "-v"));
		assertEquals("[-r,name]", parse("--", "-r", "name"));
		assertEquals("[--]", parse("--", "--"));
	}

	@Test
	public void doubleDashIsNotAValue() {
		assertMissingArgument("-r", "--");
		assertMissingArgument("-r", "--", "name");
	}

	@Test
	public void singleDash() throws ParseException {
		assertEquals("[-]", parse("-"));
		assertEquals("-r=-", parse("-r", "-"));
	}

	@Test
	public void unknownOptions() {
		assertUnrecognized("-x");
		assertUnrecognized("--unknown");
		assertUnrecognized("--unknown=1");
		assertUnrecognized("-v", "-x");
		assertUnrecognized("--runname");
		assertUnrecognized("--run-all");
		assertUnrecognized("-1");
		assertUnrecognized("-?");
	}

	@Test
	public void optionsOfTheRemovedRemoteInterfaceAreAccepted() throws ParseException {
		assertEquals("", parse("-p"));
		assertEquals("", parse("-p", "10000"));
		assertEquals("", parse("-p10000"));
		assertEquals("", parse("--remoteport"));
		assertEquals("", parse("--remoteport=10000"));
		assertEquals("", parse("-a", "secret"));
		assertEquals("", parse("--password=secret"));
		assertEquals("-d", parse("-p", "10000", "-a", "secret", "-d"));
		assertEquals("-d", parse("-p", "-d"));
		assertEquals("-d", parse("-dp"));
		assertEquals("-r=name", parse("-p", "-r", "name"));
	}

	@Test
	public void optionsOfTheRemovedRemoteInterfaceCauseWarning() throws ParseException {
		var output = new ByteArrayOutputStream();
		Main.warnAboutRemovedOptions(Main.parseCommandLine("-d", "-p", "10000", "--password=secret"), new PrintStream(output));
		var lines = output.toString().lines().toList();
		assertEquals(2, lines.size());
		assertTrue(lines.get(0).contains("-p / --remoteport"));
		assertTrue(lines.get(1).contains("-a / --password"));
	}

	@Test
	public void supportedOptionsCauseNoWarning() throws ParseException {
		var output = new ByteArrayOutputStream();
		Main.warnAboutRemovedOptions(Main.parseCommandLine("-d", "-v", "-r", "name"), new PrintStream(output));
		assertEquals("", output.toString());
	}

	@Test
	public void repeatedOptions() throws ParseException {
		assertEquals("-v", parse("-v", "-v"));
		assertEquals("-d", parse("-d", "--daemon"));
		assertEquals("-r=a,b", parse("-r", "a", "--run=b"));
		assertEquals("-P=a,b", parse("-P", "a", "-P", "b"));
	}

	@Test
	public void firstOfRepeatedValuesIsUsed() throws ParseException {
		var line = Main.parseCommandLine("-r", "a", "-r", "b", "-P", "x", "-P", "y");
		assertEquals("a", line.getOptionValue('r'));
		assertEquals("x", line.getOptionValue('P'));
	}

	@Test
	public void missingValue() {
		assertMissingArgument("-r");
		assertMissingArgument("--run");
		assertMissingArgument("-P");
		assertMissingArgument("--profiles-file");
		assertMissingArgument("-vr");
		assertMissingArgument("-r", "-v");
		assertMissingArgument("-r", "--verbose");
		assertMissingArgument("-P", "-r", "name");
	}

	@Test
	public void emptyValue() throws ParseException {
		assertEquals("-r=", parse("-r", ""));
	}

	@Test
	public void valueStartingWithDash() throws ParseException {
		assertEquals("-r=-name", parse("-r", "-name"));
		assertEquals("-r=--name", parse("-r", "--name"));
		assertEquals("-r=-1", parse("-r", "-1"));
		assertEquals("-r=-x", parse("-r", "-x"));
	}

	@Test
	public void valueStartingWithOptionNameNeedsAttachedForm() throws ParseException {
		assertMissingArgument("-r", "-vacation");
		assertMissingArgument("-r", "-daily");
		assertMissingArgument("-r", "-run");
		assertMissingArgument("-r", "-audio");
		assertMissingArgument("--run", "-photos");
		assertEquals("-r=-vacation", parse("--run=-vacation"));
		assertEquals("-r=-vacation", parse("-r-vacation"));
		assertEquals("-r=-photos", parse("--run=-photos"));
		assertEquals("-r=-v", parse("--run=-v"));
		assertEquals("-r=--verbose", parse("--run=--verbose"));
	}

	@Test
	public void balancedQuotesAreStripped() throws ParseException {
		assertEquals("-r=my profile", parse("-r", "\"my profile\""));
		assertEquals("-r=my profile", parse("--run=\"my profile\""));
		assertEquals("-r=name", parse("-r\"name\""));
		assertEquals("-P=file.xml", parse("--profiles-file=\"file.xml\""));
		assertEquals("-r=", parse("-r", "\"\""));
	}

	@Test
	public void otherQuotesAreKept() throws ParseException {
		assertEquals("-r=\"name", parse("-r", "\"name"));
		assertEquals("-r=name\"", parse("-r", "name\""));
		assertEquals("-r=a\"b\"c", parse("-r", "a\"b\"c"));
		assertEquals("-r='name'", parse("-r", "'name'"));
	}

	@Test
	public void argumentsThatAreNotOptionsAreCollected() throws ParseException {
		assertEquals("[name]", parse("name"));
		assertEquals("-v [name]", parse("name", "-v"));
		assertEquals("-d -r=a [b]", parse("-r", "a", "b", "-d"));
		assertEquals("[/h]", parse("/h"));
		assertUnrecognized("extra", "--unknown");
	}
}
