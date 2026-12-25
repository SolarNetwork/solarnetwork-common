/* ==================================================================
 * BasicInstructionDeserializerTests.java - 11/08/2021 10:12:05 AM
 *
 * Copyright 2021 SolarNetwork.net Dev Team
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as
 * published by the Free Software Foundation; either version 2 of
 * the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA
 * 02111-1307 USA
 * ==================================================================
 */

package net.solarnetwork.codec.test;

import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenExceptionOfType;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.module.SimpleModule;
import net.solarnetwork.codec.BasicInstructionDeserializer;
import net.solarnetwork.domain.BasicInstruction;
import net.solarnetwork.domain.BasicInstructionStatus;
import net.solarnetwork.domain.Instruction;
import net.solarnetwork.domain.InstructionStatus;

/**
 * Test cases for the {@link BasicInstructionDeserializer} class.
 *
 * @author matt
 * @version 1.2
 */
public class BasicInstructionDeserializerTests {

	private static final Instant TEST_DATE = LocalDateTime
			.of(2021, 8, 11, 16, 45, 1, (int) TimeUnit.MILLISECONDS.toNanos(234))
			.toInstant(ZoneOffset.UTC);
	private static final String TEST_DATE_STRING = "2021-08-11 16:45:01.234Z";

	private static final Instant TEST_STATUS_DATE = LocalDateTime
			.of(2021, 8, 11, 16, 45, 2, (int) TimeUnit.MILLISECONDS.toNanos(345))
			.toInstant(ZoneOffset.UTC);
	private static final String TEST_STATUS_DATE_STRING = "2021-08-11 16:45:02.345Z";

	/** A limit for documents that could make a parser run past their end. */
	private static final long PARSE_TIMEOUT_MS = 5_000L;

	/** JSON values that are not strings, to use in place of one. */
	private static final String[] NOT_STRINGS = new String[] { "[]", "[[]]", "[\"foo\"]", "{}",
			"{\"foo\" : [\"bar\"]}" };

	private ObjectMapper createObjectMapper(JsonDeserializer<Instruction> deserializer) {
		ObjectMapper m = new ObjectMapper();
		SimpleModule mod = new SimpleModule("Test");
		mod.addDeserializer(Instruction.class, deserializer);
		m.registerModule(mod);
		return m;
	}

	private void assertInstructionEquals(String msg, Instruction instr, Instruction expected) {
		assertThat(msg + " not null", instr, is(notNullValue()));
		assertThat(msg + " ID matches", instr.getId(), is(equalTo(expected.getId())));
		assertThat(msg + " topic matches", instr.getTopic(), is(equalTo(expected.getTopic())));
		assertThat(msg + " instr date matches", instr.getInstructionDate(),
				is(equalTo(expected.getInstructionDate())));
		assertThat(msg + " status matches", instr.getStatus(), is(equalTo(expected.getStatus())));
		assertThat(msg + " parameters match", instr.getParameterMultiMap(),
				is(equalTo(expected.getParameterMultiMap())));
	}

	@Test
	public void deserialize_noParams_noStatus() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"id\" : 1,\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\"\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		assertInstructionEquals("Instruction without params", result, expected);
	}

	@Test
	public void deserialize_noParams_withStatus_noStatusDate() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"id\" : 1,\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\",\n"
				+ " \"state\" : \"Completed\"\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstructionStatus status = new BasicInstructionStatus(1L,
				InstructionStatus.InstructionState.Completed, null);
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, status);
		assertInstructionEquals("Instruction without params", result, expected);
	}

	@Test
	public void deserialize_noParams_withStatus_withStatusDate() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"id\" : 1,\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\",\n"
				+ " \"state\" : \"Completed\",\n"
				+ "	\"statusDate\" : \"" +TEST_STATUS_DATE_STRING + "\"\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstructionStatus status = new BasicInstructionStatus(1L,
				InstructionStatus.InstructionState.Completed, TEST_STATUS_DATE);
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, status);
		assertInstructionEquals("Instruction without params", result, expected);
	}

	@Test
	public void deserialize_noParams_withStatus_withStatusDate_withResultParams() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"id\" : 1,\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\",\n"
				+ " \"state\" : \"Completed\",\n"
				+ "	\"statusDate\" : \"" +TEST_STATUS_DATE_STRING + "\",\n"
				+ " \"resultParameters\" : {\n"
					+ " \"status\" : \"bar\"\n"
				+ "}\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstructionStatus status = new BasicInstructionStatus(1L,
				InstructionStatus.InstructionState.Completed, TEST_STATUS_DATE,
				Collections.singletonMap("status", "bar"));
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, status);
		assertInstructionEquals("Instruction without params with result params", result, expected);
	}

	@Test
	public void deserialize_withParams_noStatus() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"id\" : 1,\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\",\n"
				+ "	\"parameters\" : [\n"
				+ "	  { \"name\" : \"foo\", \"value\" : \"bar\" }\n"
				+ "	]\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		expected.addParameter("foo", "bar");
		assertInstructionEquals("Local instruction with params", result, expected);
	}

	@Test
	public void deserialize_noId_noParams_noStatus() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = "{\n"
				+ "	\"topic\" : \"Mock/Topic\",\n"
				+ "	\"instructionDate\" : \"" +TEST_DATE_STRING + "\"\n"
				+ "}";
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(result.getId(), "Mock/Topic", TEST_DATE, null);
		assertInstructionEquals("Instruction without ID or params", result, expected);
	}

	@Test
	public void deserialize_withStatus_withStatusDate_withParameters_withResultParams()
			throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				{
					"id" : 1,
					"topic" : "Mock/Topic",
					"instructionDate" : "%s",
					"state" : "Completed",
					"statusDate" : "%s",
					"parameters" : {
						"a" : "b"
					},
					"resultParameters" : {
						"status" : "bar"
					}
				}
				""".formatted(TEST_DATE_STRING, TEST_STATUS_DATE_STRING);
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstructionStatus status = new BasicInstructionStatus(1L,
				InstructionStatus.InstructionState.Completed, TEST_STATUS_DATE,
				Collections.singletonMap("status", "bar"));
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, status);
		expected.addParameter("a", "b");
		assertInstructionEquals("Instruction without params with result params", result, expected);
	}

	@Test
	public void deserialize_paramsMap_notStrings() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				{
					"id" : 1,
					"topic" : "Mock/Topic",
					"instructionDate" : "%s",
					"params" : {
						"int" : 50,
						"negative" : -1500,
						"decimal" : 2.50,
						"on" : true,
						"off" : false,
						"none" : null,
						"text" : "bar"
					}
				}
				""".formatted(TEST_DATE_STRING);
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		expected.addParameter("int", "50");
		expected.addParameter("negative", "-1500");
		expected.addParameter("decimal", "2.50");
		expected.addParameter("on", "true");
		expected.addParameter("off", "false");
		expected.addParameter("text", "bar");
		assertInstructionEquals("Instruction with number and boolean params", result, expected);
	}

	@Test
	public void deserialize_parametersList_notStrings() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				{
					"id" : 1,
					"topic" : "Mock/Topic",
					"instructionDate" : "%s",
					"parameters" : [
						{ "name" : "int", "value" : 50 },
						{ "name" : "int", "value" : -1500 },
						{ "name" : "decimal", "value" : 2.50 },
						{ "name" : "on", "value" : true },
						{ "name" : "off", "value" : false },
						{ "name" : 1, "value" : "bar" }
					]
				}
				""".formatted(TEST_DATE_STRING);
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		expected.addParameter("int", "50");
		expected.addParameter("int", "-1500");
		expected.addParameter("decimal", "2.50");
		expected.addParameter("on", "true");
		expected.addParameter("off", "false");
		expected.addParameter("1", "bar");
		assertInstructionEquals("Instruction with number and boolean parameters", result, expected);
	}

	@Test
	public void deserialize_parametersList_incomplete() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				{
					"id" : 1,
					"topic" : "Mock/Topic",
					"instructionDate" : "%s",
					"parameters" : [
						{ "name" : "foo", "value" : "1" },
						{ "name" : "no-value" },
						{ "name" : "null-value", "value" : null },
						{ "value" : "no-name" },
						{ },
						null,
						{ "name" : "bar", "value" : "2" }
					]
				}
				""".formatted(TEST_DATE_STRING);
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		expected.addParameter("foo", "1");
		expected.addParameter("bar", "2");
		assertInstructionEquals("Instruction with only the complete parameters", result, expected);
	}

	@Test
	public void deserialize_parametersList_unknownProperties() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				{
					"id" : 1,
					"topic" : "Mock/Topic",
					"parameters" : [
						{ "note" : { "value" : "x", "more" : [ { } ] }, "name" : "foo", "value" : "1" },
						{ "name" : "bar", "note" : [ [ ] ], "value" : "2" }
					],
					"instructionDate" : "%s"
				}
				""".formatted(TEST_DATE_STRING);
		// @formatter:on

		// WHEN
		Instruction result = mapper.readValue(json, Instruction.class);

		// THEN
		BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
		expected.addParameter("foo", "1");
		expected.addParameter("bar", "2");
		assertInstructionEquals("Instruction without the unknown parameter properties", result,
				expected);
	}

	@Test
	public void deserialize_noParameters() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		for ( String value : new String[] { "null", "\"\"", "\" \"", "{}", "[]" } ) {
			// @formatter:off
			String json = """
					{
						"id" : 1,
						"topic" : "Mock/Topic",
						"params" : %s,
						"instructionDate" : "%s"
					}
					""".formatted(value, TEST_DATE_STRING);
			// @formatter:on

			// WHEN
			Instruction result = mapper.readValue(json, Instruction.class);

			// THEN
			BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, null);
			assertInstructionEquals("Instruction with params " + value, result, expected);
		}
	}

	@Test
	public void deserialize_invalidParameters() {
		// GIVEN
		final ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		final String notText = "An instruction parameter must be a string, number, or boolean.";
		final String notObject = "Each instruction parameter in an array must be an object.";
		final String notParameters = "Instruction parameters must be an object or an array.";

		final Map<String, String> messages = new LinkedHashMap<>();
		messages.put("{\"foo\" : {\"bar\" : \"1\"}}", notText);
		messages.put("{\"foo\" : [\"1\", \"2\"]}", notText);
		messages.put("{\"foo\" : []}", notText);
		messages.put("[{\"name\" : \"foo\", \"value\" : {\"bar\" : \"1\"}}]", notText);
		messages.put("[{\"name\" : \"foo\", \"value\" : [\"1\"]}]", notText);
		messages.put("[{\"name\" : [\"foo\"], \"value\" : \"1\"}]", notText);
		messages.put("[\"foo\"]", notObject);
		messages.put("[1]", notObject);
		messages.put("\"foo\"", notParameters);
		messages.put("1", notParameters);
		messages.put("true", notParameters);

		for ( Entry<String, String> e : messages.entrySet() ) {
			final String json = """
					{"topic" : "Mock/Topic", "params" : %s}
					""".formatted(e.getKey());

			// @formatter:off
			thenExceptionOfType(MismatchedInputException.class)
				.as("Refused params %s", e.getKey())
				// WHEN
				.isThrownBy(() -> mapper.readValue(json, Instruction.class))
				// THEN
				.as("Problem with params %s described", e.getKey())
				.withMessageContaining(e.getValue())
				;
			// @formatter:on
		}
	}

	@Test(timeout = PARSE_TIMEOUT_MS)
	public void deserialize_parametersList_ofArrays() {
		// GIVEN
		final ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		for ( String value : new String[] { "[[]]", "[[\"foo\", \"1\"]]",
				"[[{\"name\" : \"foo\", \"value\" : \"1\"}]]" } ) {
			final String json = """
					{"topic" : "Mock/Topic", "parameters" : %s}
					""".formatted(value);

			// @formatter:off
			thenExceptionOfType(MismatchedInputException.class)
				.as("Refused parameters %s", value)
				// WHEN
				.isThrownBy(() -> mapper.readValue(json, Instruction.class))
				// THEN
				.as("Problem with parameters %s described", value)
				.withMessageContaining("Each instruction parameter in an array must be an object.")
				;
			// @formatter:on
		}
	}

	@Test(timeout = PARSE_TIMEOUT_MS)
	public void deserialize_topic_notString() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		for ( String value : NOT_STRINGS ) {
			// @formatter:off
			String last = """
					{
						"id" : 1,
						"instructionDate" : "%s",
						"params" : { "foo" : "bar" },
						"topic" : %s
					}
					""".formatted(TEST_DATE_STRING, value);
			String first = """
					{
						"topic" : %s,
						"id" : 1,
						"instructionDate" : "%s",
						"params" : { "foo" : "bar" }
					}
					""".formatted(value, TEST_DATE_STRING);
			// @formatter:on

			for ( String json : new String[] { last, first } ) {
				// WHEN
				Instruction result = mapper.readValue(json, Instruction.class);

				// THEN
				BasicInstruction expected = new BasicInstruction(1L, null, TEST_DATE, null);
				expected.addParameter("foo", "bar");
				assertInstructionEquals("Instruction " + json, result, expected);
			}
		}
	}

	@Test(timeout = PARSE_TIMEOUT_MS)
	public void deserialize_state_notString() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		for ( String value : NOT_STRINGS ) {
			// @formatter:off
			String last = """
					{
						"id" : 1,
						"topic" : "Mock/Topic",
						"instructionDate" : "%s",
						"params" : { "foo" : "bar" },
						"state" : %s
					}
					""".formatted(TEST_DATE_STRING, value);
			String first = """
					{
						"state" : %s,
						"id" : 1,
						"topic" : "Mock/Topic",
						"instructionDate" : "%s",
						"params" : { "foo" : "bar" }
					}
					""".formatted(value, TEST_DATE_STRING);
			// @formatter:on

			for ( String json : new String[] { last, first } ) {
				// WHEN
				Instruction result = mapper.readValue(json, Instruction.class);

				// THEN
				BasicInstructionStatus status = new BasicInstructionStatus(1L,
						InstructionStatus.InstructionState.Unknown, null);
				BasicInstruction expected = new BasicInstruction(1L, "Mock/Topic", TEST_DATE, status);
				expected.addParameter("foo", "bar");
				assertInstructionEquals("Instruction " + json, result, expected);
			}
		}
	}

	@Test
	public void deserialize_array() throws IOException {
		// GIVEN
		ObjectMapper mapper = createObjectMapper(BasicInstructionDeserializer.INSTANCE);

		// @formatter:off
		String json = """
				[
					{"topic" : "SetControlParameter", "params" : {"/battery/rate" : -1500}},
					{"topic" : "SetControlParameter", "params" : {"/grid/target" : "-1250"}}
				]
				""";
		// @formatter:on

		// WHEN
		Instruction[] result = mapper.readValue(json, Instruction[].class);

		// THEN
		// @formatter:off
		then(result)
			.as("Params of all instructions parsed")
			.extracting(Instruction::getParameterMap)
			.containsExactly(Map.of("/battery/rate", "-1500"), Map.of("/grid/target", "-1250"))
			;
		// @formatter:on
	}

}
