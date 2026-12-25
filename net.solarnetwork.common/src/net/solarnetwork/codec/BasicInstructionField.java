/* ==================================================================
 * BasicInstructionField.java - 11/08/2021 3:22:37 PM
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

package net.solarnetwork.codec;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.jspecify.annotations.Nullable;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import net.solarnetwork.codec.JsonDateUtils.InstantDeserializer;
import net.solarnetwork.codec.JsonDateUtils.InstantSerializer;
import net.solarnetwork.domain.BasicInstruction;
import net.solarnetwork.domain.InstructionStatus;

/**
 * Fields for {@link BasicInstruction} de/serialization.
 *
 * @author matt
 * @version 1.2
 * @since 2.0
 */
public enum BasicInstructionField implements IndexedField {

	/** The topic. */
	Topic(0, "topic"),

	/** The ID. */
	Id(1, "id"),

	/** The instruction date. */
	InstructionDate(2, "instructionDate"),

	/** The parameters. */
	Params(3, "params"),

	/** The parameters. */
	Parameters(4, "parameters"),

	/** The status. */
	Status(5, "status"),

	;

	/** A field map. */
	public static final Map<String, BasicInstructionField> FIELD_MAP = IndexedField
			.fieldMap(BasicInstructionField.class);

	private final int index;
	private final String fieldName;

	private BasicInstructionField(int index, String fieldName) {
		this.index = index;
		this.fieldName = fieldName;
	}

	@Override
	public int getIndex() {
		return index;
	}

	@Override
	public String getFieldName() {
		return fieldName;
	}

	@Override
	public @Nullable Object parseValue(JsonParser parser, DeserializationContext ctxt)
			throws IOException, JsonProcessingException {
		switch (this) {
			case Id:
				parser.nextToken();
				return parser.getLongValue();

			case Topic: {
				final String topic = parser.nextTextValue();
				// skip an object or array, to continue with the next property
				parser.skipChildren();
				return topic;
			}

			case InstructionDate:
				parser.nextToken();
				return InstantDeserializer.INSTANCE.deserialize(parser, ctxt);

			case Params:
			case Parameters:
				return parseParameters(parser, ctxt);

			case Status:
				parser.nextToken();
				return BasicInstructionStatusDeserializer.INSTANCE.deserialize(parser, ctxt);

			default:
				return null;
		}
	}

	@SuppressWarnings("unchecked")
	@Override
	public void writeValue(JsonGenerator generator, SerializerProvider provider, @Nullable Object value)
			throws IOException, JsonProcessingException {
		if ( value == null ) {
			return;
		}
		switch (this) {
			case Id:
				generator.writeNumberField(fieldName, ((Number) value).longValue());
				break;

			case Topic:
				generator.writeStringField(fieldName, value.toString());
				break;

			case InstructionDate:
				generator.writeFieldName(fieldName);
				InstantSerializer.INSTANCE.serialize((Instant) value, generator, provider);
				break;

			case Params:
			case Parameters:
				writeParameters((Map<String, List<String>>) value, generator, provider);
				break;

			case Status:
				BasicInstructionStatusSerializer.EMBEDDED_INSTANCE.serialize((InstructionStatus) value,
						generator, provider);
				break;

			default:
				// nothing
		}
	}

	/**
	 * Parse instruction parameters.
	 *
	 * <p>
	 * The parameters can be an object of names and values, or an array of
	 * objects with {@code name} and {@code value} properties. Values that are
	 * numbers or booleans are kept as text, and a parameter without a name or a
	 * value is left out.
	 * </p>
	 *
	 * @param p
	 *        the parser
	 * @param ctxt
	 *        the context
	 * @return the parameters, or {@code null} if there are none
	 * @throws MismatchedInputException
	 *         if the parameters are neither an object nor an array, an array
	 *         element is not an object, or a name or value is an object or
	 *         array
	 */
	private static @Nullable Map<String, List<String>> parseParameters(JsonParser p,
			DeserializationContext ctxt) throws IOException {
		JsonToken t = p.nextToken();
		switch (t) {
			case START_ARRAY:
				return parseParameterList(p, ctxt);

			case START_OBJECT:
				return parseParameterMap(p, ctxt);

			case VALUE_NULL:
				return null;

			default:
				if ( t == JsonToken.VALUE_STRING && p.getText().isBlank() ) {
					return null;
				}
				throw MismatchedInputException.from(p, Map.class,
						"Instruction parameters must be an object or an array.");
		}
	}

	private static Map<String, List<String>> parseParameterList(JsonParser p,
			DeserializationContext ctxt) throws IOException {
		assert p.currentToken() == JsonToken.START_ARRAY;
		Map<String, List<String>> result = new LinkedHashMap<>(8);
		JsonToken t = null;
		while ( (t = p.nextToken()) != JsonToken.END_ARRAY ) {
			if ( t == JsonToken.VALUE_NULL ) {
				continue;
			} else if ( t != JsonToken.START_OBJECT ) {
				throw MismatchedInputException.from(p, Map.class,
						"Each instruction parameter in an array must be an object.");
			}
			String paramName = null;
			String paramValue = null;
			String f;
			while ( (f = p.nextFieldName()) != null ) {
				switch (f) {
					case "name":
						paramName = parseParameterText(p);
						break;

					case "value":
						paramValue = parseParameterText(p);
						break;

					default:
						// not a known property
						p.nextToken();
						p.skipChildren();
				}
			}
			if ( paramName != null && paramValue != null ) {
				result.computeIfAbsent(paramName, k -> new ArrayList<>(1)).add(paramValue);
			}
		}
		return result;
	}

	private static Map<String, List<String>> parseParameterMap(JsonParser p, DeserializationContext ctxt)
			throws IOException {
		assert p.currentToken() == JsonToken.START_OBJECT;
		Map<String, List<String>> result = new LinkedHashMap<>(8);
		String f;
		while ( (f = p.nextFieldName()) != null ) {
			String s = parseParameterText(p);
			if ( s != null ) {
				result.computeIfAbsent(f, k -> new ArrayList<>(1)).add(s);
			}
		}
		return result;
	}

	/**
	 * Parse the next value as the text of a parameter name or value.
	 *
	 * @param p
	 *        the parser
	 * @return the text, which for a number or boolean is how it is written in
	 *         JSON, or {@code null} if the value is {@code null}
	 * @throws MismatchedInputException
	 *         if the value is an object or array
	 */
	private static @Nullable String parseParameterText(JsonParser p) throws IOException {
		if ( p.nextToken().isStructStart() ) {
			throw MismatchedInputException.from(p, String.class,
					"An instruction parameter must be a string, number, or boolean.");
		}
		return p.getValueAsString();
	}

	private void writeParameters(Map<String, List<String>> value, JsonGenerator generator,
			SerializerProvider provider) throws IOException {
		if ( value == null || value.isEmpty() ) {
			return;
		}
		generator.writeFieldName(fieldName);
		switch (this) {
			case Params:
				writeParameterList(value, generator, provider);
				break;

			case Parameters:
				writeParameterMap(value, generator, provider);
				break;

			default:
				// nothing to do
		}
	}

	private static void writeParameterList(Map<String, List<String>> value, JsonGenerator generator,
			SerializerProvider provider) throws IOException {
		assert value != null;
		int size = 0;
		for ( List<String> l : value.values() ) {
			size += l.size();
		}
		generator.writeStartArray(value, size);
		for ( Entry<String, List<String>> me : value.entrySet() ) {
			for ( String v : me.getValue() ) {
				generator.writeStartObject();
				generator.writeStringField("name", me.getKey());
				generator.writeStringField("value", v);
				generator.writeEndObject();
			}
		}
		generator.writeEndArray();
	}

	private static void writeParameterMap(Map<String, List<String>> value, JsonGenerator generator,
			SerializerProvider provider) throws IOException {
		assert value != null;
		generator.writeStartObject(value, value.size());
		for ( Entry<String, List<String>> me : value.entrySet() ) {
			String v = (me.getValue() != null && !me.getValue().isEmpty() ? me.getValue().get(0) : null);
			if ( v == null ) {
				continue;
			}
			generator.writeStringField(me.getKey(), v);
		}
		generator.writeEndObject();
	}

}
