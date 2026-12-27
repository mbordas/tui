/* Copyright (c) 2026, Mathieu Bordas
All rights reserved.

Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:

1- Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
2- Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
3- Neither the name of the copyright holder nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
*/

package tui.http;

import tui.json.JsonArray;
import tui.json.JsonDouble;
import tui.json.JsonException;
import tui.json.JsonObject;
import tui.json.JsonParserNoDependency;
import tui.json.JsonValue;
import tui.ui.components.form.FormInputFile;

import javax.servlet.MultipartConfigElement;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.Part;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RequestReader {

	private static Logger LOG = Logger.getLogger(RequestReader.class.getSimpleName());

	public static final String FORM_ENCTYPE = "multipart/form-data";
	public static final String FORMAT_DAY = "yyyy-MM-dd";

	public static final int DEFAULT_MAX_REQUEST_SIZE_bytes = 1024 * 1024;

	/**
	 * Name of the attribute that a backend can set on the {@link HttpServletRequest}, before creating the {@link RequestReader}, in order to
	 * change the maximum size of what is loaded in memory: the JSON content, or all the text fields of a form. Default is
	 * {@link #DEFAULT_MAX_REQUEST_SIZE_bytes}.
	 * This is a server-side attribute, neither an HTTP header nor a parameter: the client can't change it.
	 * With a {@link TUIBackend}, use {@link TUIBackend#setMaxRequestSize_bytes(int)} instead.
	 */
	public static final String ATTRIBUTE_MAX_REQUEST_SIZE_bytes = "tui.maxRequestSize_bytes";

	public static final long DEFAULT_MAX_UPLOAD_SIZE_bytes = 10 * 1024 * 1024;

	/**
	 * Same as {@link #ATTRIBUTE_MAX_REQUEST_SIZE_bytes} for the maximum size of a whole form, including its files. Default is
	 * {@link #DEFAULT_MAX_UPLOAD_SIZE_bytes}. It can be greater because the files are not loaded in memory.
	 * With a {@link TUIBackend}, use {@link TUIBackend#setMaxUploadSize_bytes(long)} instead.
	 */
	public static final String ATTRIBUTE_MAX_UPLOAD_SIZE_bytes = "tui.maxUploadSize_bytes";

	/** Bigger parts are written in a temporary file. */
	private static final int MAX_PART_SIZE_IN_MEMORY_bytes = 256;

	private static final String JSON_FORMAT_ERROR = "Invalid JSON: an array of [name, value] pairs is expected";

	private record FileInput(String name, InputStream inputStream) {
	}

	private final Map<String, String> m_parameters = new HashMap<>();
	private final Map<String, FileInput> m_files = new HashMap<>();

	public RequestReader(HttpServletRequest request) {
		final String contentType = request.getContentType();
		try {
			if(contentType != null && contentType.startsWith("multipart/")) {
				readParts(request);
			} else {
				for(Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
					m_parameters.put(entry.getKey(), entry.getValue()[0]);
				}
				m_parameters.putAll(getPostContentAsMap(request));
			}
		} catch(RequestTooLargeException e) {
			throw e;
		} catch(Exception e) {
			throw new RuntimeException(e);
		}
	}

	private void readParts(HttpServletRequest request) throws IOException, ServletException {
		final int maxTextSize_bytes = getMaxRequestSize_bytes(request);
		// Having one directory per request makes sure that everything is deleted, even when the upload is interrupted.
		final Path directory = Files.createTempDirectory("tui-upload-");
		try {
			long textSize_bytes = 0;
			for(Part part : getParts(request, directory)) {
				final String name = part.getName();

				if(name.startsWith(FormInputFile.INPUT_NAME_PREFIX)) {
					m_files.put(name.substring(FormInputFile.INPUT_NAME_PREFIX.length()),
							new FileInput(part.getSubmittedFileName(), new UploadedFileStream(part.getInputStream(), directory)));
				} else {
					textSize_bytes += part.getSize();
					if(textSize_bytes > maxTextSize_bytes) {
						throw buildRequestTooLargeException(request, maxTextSize_bytes);
					}
					try(InputStream input = part.getInputStream()) {
						m_parameters.put(name, new String(input.readAllBytes()));
					}
				}
			}
		} finally {
			// The files that are already opened can still be read after that.
			deleteDirectory(directory);
		}
	}

	private static void deleteDirectory(Path directory) {
		try {
			if(Files.exists(directory)) {
				try(DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
					for(Path file : files) {
						Files.delete(file);
					}
				}
				Files.delete(directory);
			}
		} catch(IOException e) {
			// Windows doesn't delete an opened file: it is done when the stream is closed.
			LOG.log(Level.FINE, "Temporary directory not deleted yet: " + directory, e);
		}
	}

	/**
	 * Deletes the temporary file when it is closed, for the systems where an opened file can't be deleted.
	 */
	private static class UploadedFileStream extends FilterInputStream {
		private final Path m_directory;

		UploadedFileStream(InputStream input, Path directory) {
			super(input);
			m_directory = directory;
		}

		@Override
		public void close() throws IOException {
			super.close();
			deleteDirectory(m_directory);
		}
	}

	public String getStringParameter(String key, String defaultValue) {
		final String rawValue = m_parameters.getOrDefault(key, defaultValue);
		if(rawValue != null) {
			// In multi-line values from text areas, the browser seems to change \n to \r\n
			return rawValue.replaceAll("\\r", "");
		} else {
			return null;
		}
	}

	public String getStringParameter(String key) {
		return getStringParameter(key, null);
	}

	public Integer getIntegerParameter(String key) {
		final String valueStr = getStringParameter(key);
		return valueStr == null ? null : Integer.valueOf(valueStr);
	}

	public int getIntParameter(String key) {
		final Integer result = getIntegerParameter(key);
		if(result == null) {
			throw new NullPointerException(String.format("expected parameter '%s' not found in request", key));
		} else {
			return result;
		}
	}

	public int getIntParameter(String key, int defaultValue) {
		final Integer result = getIntegerParameter(key);
		if(result == null) {
			return defaultValue;
		} else {
			return result;
		}
	}

	public long getLongParameter(String key) {
		final String stringValue = getStringParameter(key);
		if(stringValue == null) {
			throw new NullPointerException(String.format("expected parameter '%s' not found in request", key));
		} else {
			return Long.parseLong(stringValue);
		}
	}

	public double getDoubleParameter(String key) {
		final String stringValue = getStringParameter(key);
		if(stringValue == null) {
			throw new NullPointerException(String.format("expected parameter '%s' not found in request", key));
		} else {
			return Double.parseDouble(stringValue);
		}
	}

	public double getDoubleParameter(String key, double defaultValue) {
		final String stringValue = getStringParameter(key);
		if(stringValue == null) {
			return defaultValue;
		} else {
			return Double.parseDouble(stringValue);
		}
	}

	public Date getDateParameter(String key, Locale locale) throws ParseException {
		final String stringValue = getStringParameter(key);
		if(stringValue == null) {
			throw new NullPointerException(String.format("expected parameter '%s' not found in request", key));
		} else {
			return parseDate(stringValue, locale);
		}
	}

	public Date getDateParameter(String key, Locale locale, Date defaultValue) throws ParseException {
		final String stringValue = getStringParameter(key);
		if(stringValue == null) {
			return defaultValue;
		} else {
			return parseDate(stringValue, locale);
		}
	}

	/**
	 * @param yyyyMMdd_HHmmss Supports precision in minutes or seconds
	 */
	public static Date parseDate(String yyyyMMdd_HHmmss, Locale locale) throws ParseException {
		SimpleDateFormat formatter = yyyyMMdd_HHmmss.length() == "yyyy-MM-ddTHH:mm".length() ?
				new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", locale)
				: new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", locale);
		return formatter.parse(yyyyMMdd_HHmmss);
	}

	public static Date parseDay(String yyyMMdd_HHmm, Locale locale) throws ParseException {
		SimpleDateFormat formatter = new SimpleDateFormat(FORMAT_DAY, locale);
		return formatter.parse(yyyMMdd_HHmm);
	}

	public static String toInputString(Date day, Locale locale) {
		SimpleDateFormat formatter = new SimpleDateFormat(FORMAT_DAY, locale);
		return formatter.format(day);
	}

	public boolean getCheckboxParameter(String key) {
		final Boolean value = getCheckboxParameter(key, null);
		if(value == null) {
			final String valueStr = getStringParameter(key);
			throw new IllegalArgumentException(String.format("Unexpected request parameter value for checkbox '%s': %s", key, valueStr));
		} else {
			return value;
		}
	}

	public Boolean getCheckboxParameter(String key, Boolean defaultValue) {
		final String valueStr = getStringParameter(key);
		return parseCheckboxParameter(valueStr, defaultValue);
	}

	public static Boolean parseCheckboxParameter(String value, Boolean defaultValue) {
		if("on".equals(value)) {
			return true;
		} else if("off".equals(value)) {
			return false;
		} else {
			return defaultValue;
		}
	}

	/**
	 * @return The content of the uploaded file, or null. The stream should be closed after use, so that the temporary file is deleted on
	 * every system.
	 */
	public InputStream getFileInputStream(String key) {
		return m_files.containsKey(key) ? m_files.get(key).inputStream : null;
	}

	static Map<String, String> getPostContentAsMap(HttpServletRequest request) throws IOException {
		final String json = getPostContent(request);
		return parsePostMap(json);
	}

	static String getPostContent(HttpServletRequest request) throws IOException {
		final int maxSize_bytes = getMaxRequestSize_bytes(request);
		if(request.getContentLengthLong() > maxSize_bytes) {
			throw buildRequestTooLargeException(request, maxSize_bytes);
		}

		// The announced length may be missing, so the content has to be checked as well.
		final ServletInputStream inputStream = request.getInputStream();
		final byte[] content = inputStream.readNBytes(maxSize_bytes);
		if(content.length == maxSize_bytes && inputStream.read() != -1) {
			throw buildRequestTooLargeException(request, maxSize_bytes);
		}
		return new String(content, StandardCharsets.UTF_8);
	}

	private static Collection<Part> getParts(HttpServletRequest request, Path directory) throws IOException, ServletException {
		final long maxSize_bytes = getLimit(request, ATTRIBUTE_MAX_UPLOAD_SIZE_bytes, DEFAULT_MAX_UPLOAD_SIZE_bytes);
		if(request.getContentLengthLong() > maxSize_bytes) {
			throw buildUploadTooLargeException(request, maxSize_bytes);
		}

		final MultipartConfigElement multipartConfigElement = new MultipartConfigElement(directory.toString(), maxSize_bytes,
				maxSize_bytes, MAX_PART_SIZE_IN_MEMORY_bytes);
		request.setAttribute("org.eclipse.multipartConfig", multipartConfigElement);
		request.setAttribute("org.eclipse.jetty.multipartConfig", multipartConfigElement); // supports for older jetty version
		try {
			return request.getParts();
		} catch(IllegalStateException e) {
			// The announced length may be missing: in that case the server checks the size while it reads the content.
			if(e.getMessage() != null && e.getMessage().contains("exceeds")) {
				throw buildUploadTooLargeException(request, maxSize_bytes);
			}
			throw e;
		}
	}

	private static int getMaxRequestSize_bytes(HttpServletRequest request) {
		return (int) Math.min(getLimit(request, ATTRIBUTE_MAX_REQUEST_SIZE_bytes, DEFAULT_MAX_REQUEST_SIZE_bytes), Integer.MAX_VALUE);
	}

	private static long getLimit(HttpServletRequest request, String attributeName, long defaultValue) {
		return request.getAttribute(attributeName) instanceof Number configuredLimit ? configuredLimit.longValue() : defaultValue;
	}

	private static RequestTooLargeException buildRequestTooLargeException(HttpServletRequest request, int maxSize_bytes) {
		return buildTooLargeException(request, "its JSON content or its text fields exceed", maxSize_bytes, ATTRIBUTE_MAX_REQUEST_SIZE_bytes,
				"setMaxRequestSize_bytes(int)");
	}

	private static RequestTooLargeException buildUploadTooLargeException(HttpServletRequest request, long maxSize_bytes) {
		return buildTooLargeException(request, "its form (including files) exceeds", maxSize_bytes, ATTRIBUTE_MAX_UPLOAD_SIZE_bytes,
				"setMaxUploadSize_bytes(long)");
	}

	private static RequestTooLargeException buildTooLargeException(HttpServletRequest request, String cause, long maxSize_bytes,
			String attributeName, String setterName) {
		final String message = String.format("Request to %s rejected: %s the limit of %d bytes.", request.getRequestURI(), cause,
				maxSize_bytes);
		LOG.log(Level.WARNING, message + String.format(" If such a size is expected, increase the limit by setting the request's attribute"
				+ " '%s' in your backend, or with TUIBackend.%s.", attributeName, setterName));
		return new RequestTooLargeException(message);
	}

	static Map<String, String> parsePostMap(String json) {
		final Map<String, String> result = new LinkedHashMap<>();
		if(json.isBlank()) {
			return result;
		}

		// The content may include a password or personal data, so it must appear neither in the logs nor in the exceptions.
		try {
			if(!(JsonParserNoDependency.parse(json) instanceof JsonArray entries)) {
				throw new JsonException(JSON_FORMAT_ERROR);
			}
			for(JsonObject item : entries.getItems()) {
				if(!(item instanceof JsonArray entry) || entry.size() != 2) {
					throw new JsonException(JSON_FORMAT_ERROR);
				}
				result.put(toParameter(entry.get(0)), toParameter(entry.get(1)));
			}
		} catch(JsonException e) {
			LOG.log(Level.SEVERE, e.getMessage());
			throw e;
		}
		return result;
	}

	private static String toParameter(JsonObject value) {
		if(value instanceof JsonDouble number) {
			return BigDecimal.valueOf(number.getValue()).toPlainString();
		} else if(value instanceof JsonValue<?> simpleValue) {
			return String.valueOf(simpleValue.getValue());
		} else {
			return value.toJson();
		}
	}
}
