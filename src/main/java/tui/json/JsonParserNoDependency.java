/*
 * Copyright (c) 2012-2026 Smart Grid Energy
 * All Right Reserved
 * http://www.smartgridenergy.fr
 */

package tui.json;

import java.math.BigDecimal;

public class JsonParserNoDependency {

	/** Prevents a malicious content from causing a {@link StackOverflowError}. */
	private static final int MAX_DEPTH = 512;

	/** Converting a very long number would be slow. */
	private static final int MAX_NUMBER_LENGTH = 1000;

	private final String m_json;
	private int m_index = 0;
	private int m_depth = 0;

	private JsonParserNoDependency(String json) {
		m_json = json;
	}

	private JsonObject parse() {
		skipWhitespace();
		char c = peek();
		if(c == '{') {
			return parseMap();
		}
		if(c == '[') {
			return parseArray();
		}
		throw buildException("'{' or '[' expected");
	}

	private JsonMap parseMap() {
		JsonMap map = new JsonMap(null);
		consume('{');
		enter();
		skipWhitespace();

		if(peek() == '}') {
			consume('}');
			m_depth--;
			return map;
		}

		while(true) {
			skipWhitespace();
			JsonString key = parseString();
			skipWhitespace();
			consume(':');
			skipWhitespace();
			JsonObject value = parseValue();
			map.setChild(key.getValue(), value);
			skipWhitespace();

			char c = consume(',', '}');
			if(c == '}') {
				break;
			}
		}
		m_depth--;

		final String type = map.getAttributeOrNull(JsonObject.KEY_TYPE);
		if(type != null) {
			map.setType(type);
			map.removeAttribute(JsonObject.KEY_TYPE);
		}

		return map;
	}

	private JsonArray parseArray() {
		JsonArray list = new JsonArray();
		consume('[');
		enter();
		skipWhitespace();

		if(peek() == ']') {
			consume(']');
			m_depth--;
			return list;
		}

		while(true) {
			skipWhitespace();
			JsonObject value = parseValue();
			list.add(value);
			skipWhitespace();

			char c = consume(',', ']');
			if(c == ']') {
				break;
			}
		}
		m_depth--;

		return list;
	}

	private JsonObject parseValue() {
		skipWhitespace();
		char c = peek();

		if(c == '"') {
			return parseString();
		}
		if(c == '{') {
			return parseMap();
		}
		if(c == '[') {
			return parseArray();
		}
		if(c == 't' || c == 'f') {
			return parseBoolean();
		}
		if(c == 'n') {
			return parseNull();
		}
		return parseNumber();
	}

	private JsonNull parseNull() {
		if(m_json.startsWith("null", m_index)) {
			m_index += 4;
			return new JsonNull();
		}
		throw buildException("null expected");
	}

	private JsonBoolean parseBoolean() {
		if(m_json.startsWith("true", m_index)) {
			m_index += 4;
			return new JsonBoolean(true);
		}
		if(m_json.startsWith("false", m_index)) {
			m_index += 5;
			return new JsonBoolean(false);
		}
		throw buildException("boolean expected");
	}

	private JsonString parseString() {
		consume('"');
		StringBuilder sb = new StringBuilder();

		while(peek() != '"') {
			char c = next();
			if(c == '\\') {
				char escaped = next();
				switch(escaped) {
				case '"':
					sb.append('"');
					break;
				case '\\':
					sb.append('\\');
					break;
				case '/':
					sb.append('/');
					break;
				case 'b':
					sb.append('\b');
					break;
				case 'f':
					sb.append('\f');
					break;
				case 'n':
					sb.append('\n');
					break;
				case 'r':
					sb.append('\r');
					break;
				case 't':
					sb.append('\t');
					break;
				case 'u':
					sb.append(parseUnicode());
					break;
				default:
					throw buildException("unknown escape character");
				}
			} else {
				sb.append(c);
			}
		}

		consume('"');
		return new JsonString(sb.toString());
	}

	/**
	 * Gives the character of an escape sequence like \\u00e9, the index being after the 'u'.
	 */
	private char parseUnicode() {
		int code = 0;
		for(int i = 0; i < 4; i++) {
			final int digit = Character.digit(next(), 16);
			if(digit < 0) {
				throw buildException("4 hexadecimal digits expected");
			}
			code = code * 16 + digit;
		}
		return (char) code;
	}

	private JsonValue<?> parseNumber() {
		int start = m_index;
		while(m_index < m_json.length() && "-0123456789.eE".indexOf(m_json.charAt(m_index)) >= 0) {
			m_index++;
		}
		String num = m_json.substring(start, m_index);
		if(num.length() > MAX_NUMBER_LENGTH) {
			throw buildException("number too long");
		}
		try {
			final BigDecimal number = new BigDecimal(num);
			if(num.matches("-?\\d+") && number.toBigInteger().bitLength() < Long.SIZE) {
				return new JsonLong(number.longValue());
			}
			if(Double.isInfinite(number.doubleValue())) {
				throw buildException("number too large");
			}
			return new JsonDouble(number.doubleValue());
		} catch(NumberFormatException e) {
			m_index = start;
			throw buildException("value expected");
		}
	}

	/**
	 * Gives the current character. Where the index is pointing to.
	 */
	private char peek() {
		if(m_index >= m_json.length()) {
			throw buildException("unexpected end");
		}
		return m_json.charAt(m_index);
	}

	/**
	 * Gives the current character and moves the index to the next character.
	 */
	private char next() {
		final char result = peek();
		m_index++;
		return result;
	}

	private void skipWhitespace() {
		while(m_index < m_json.length() && Character.isWhitespace(m_json.charAt(m_index))) {
			m_index++;
		}
	}

	private void consume(char expected) {
		if(peek() != expected) {
			throw buildException("'" + expected + "' expected");
		}
		m_index++;
	}

	private char consume(char option1, char option2) {
		char c = peek();
		if(c != option1 && c != option2) {
			throw buildException("'" + option1 + "' or '" + option2 + "' expected");
		}
		m_index++;
		return c;
	}

	private void enter() {
		if(++m_depth > MAX_DEPTH) {
			throw buildException("too many nested levels");
		}
	}

	private void checkEnd() {
		skipWhitespace();
		if(m_index < m_json.length()) {
			throw buildException("end expected");
		}
	}

	/**
	 * The message must not include any part of the content, because it may be written in logs and the content may be confidential.
	 */
	private JsonException buildException(String problem) {
		return new JsonException("Invalid JSON at character %d of %d: %s", m_index + 1, m_json.length(), problem);
	}

	/**
	 * @throws JsonException if the content is not a valid array or map.
	 */
	public static JsonObject parse(String json) {
		final JsonParserNoDependency parser = new JsonParserNoDependency(json);
		final JsonObject result = parser.parse();
		parser.checkEnd();
		return result;
	}

	/**
	 * @throws JsonException if the content is not a valid map.
	 */
	public static JsonMap parseMap(String json) {
		final JsonParserNoDependency parser = new JsonParserNoDependency(json);
		parser.skipWhitespace();
		final JsonMap result = parser.parseMap();
		parser.checkEnd();
		return result;
	}
}
