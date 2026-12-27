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

package tui.test;

import tui.ui.components.form.FormInputFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.Authenticator;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cookies are ignored. Redirections are followed for GET requests only.
 */
public class TestHTTPClient {

	public static final int DEFAULT_CONNECTION_TIMEOUT_ms = 19_000;
	public static final int DEFAULT_RESPONSE_TIMEOUT_ms = 39_000;

	private final HttpClient m_getClient = buildHttpClient(HttpClient.Redirect.NORMAL);
	private final HttpClient m_postClient = buildHttpClient(HttpClient.Redirect.NEVER);
	private final String m_host;
	private final int m_port;

	public TestHTTPClient(String host, int port) {
		m_host = host;
		m_port = port;
	}

	private static HttpClient buildHttpClient(HttpClient.Redirect redirect) {
		final HttpClient.Builder builder = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.connectTimeout(Duration.ofMillis(DEFAULT_CONNECTION_TIMEOUT_ms))
				.followRedirects(redirect);
		if(Authenticator.getDefault() != null) {
			builder.authenticator(Authenticator.getDefault());
		}
		return builder.build();
	}

	public String callBackend(String target, Map<String, Object> parameters, boolean multipart) {
		final HttpRequest.Builder request = buildRequest(buildUrl(target));
		final HttpResponse<String> response;
		try {
			if(parameters == null) {
				request.POST(BodyPublishers.noBody());
			} else if(multipart) {
				setMultipartContent(request, parameters);
			} else {
				setUrlEncodedContent(request, parameters);
			}
			response = send(m_postClient, request.build(), HttpResponse.BodyHandlers.ofString());
		} catch(IOException e) {
			throw new TestExecutionException(e);
		}
		if(!isSuccessful(response)) {
			throw new TestExecutionException("HTTP error %d", response.statusCode());
		}
		return response.body();
	}

	public void download(String target, Map<String, Object> parameters, OutputStream outputStream, boolean multipart) throws IOException {
		final HttpResponse<InputStream> response;
		if(multipart) {
			final HttpRequest.Builder request = buildRequest(buildUrl(target));
			setUrlEncodedContent(request, parameters);
			response = send(m_postClient, request.build(), HttpResponse.BodyHandlers.ofInputStream());
		} else {
			final String url = buildUrl(target);
			final String separator = url.contains("?") ? "&" : "?";
			final HttpRequest.Builder request = buildRequest(parameters.isEmpty() ? url : url + separator + encode(parameters));
			response = send(m_getClient, request.GET().build(), HttpResponse.BodyHandlers.ofInputStream());
		}

		try(InputStream content = response.body()) {
			if(!isSuccessful(response)) {
				throw new IOException(String.format("HTTP error %d", response.statusCode()));
			}
			content.transferTo(outputStream);
		}
	}

	private String buildUrl(String target) {
		return String.format("http://%s:%d/%s", m_host, m_port, target.startsWith("/") ? target.substring(1) : target);
	}

	private static HttpRequest.Builder buildRequest(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(DEFAULT_RESPONSE_TIMEOUT_ms));
	}

	private static <T> HttpResponse<T> send(HttpClient client, HttpRequest request, HttpResponse.BodyHandler<T> bodyHandler)
			throws IOException {
		try {
			return client.send(request, bodyHandler);
		} catch(InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new InterruptedIOException("Interrupted while waiting for the response");
		}
	}

	private static boolean isSuccessful(HttpResponse<?> response) {
		return response.statusCode() >= 200 && response.statusCode() < 300;
	}

	private static void setUrlEncodedContent(HttpRequest.Builder request, Map<String, Object> parameters) {
		request.header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
		request.POST(BodyPublishers.ofString(encode(parameters)));
	}

	private static String encode(Map<String, Object> parameters) {
		return parameters.entrySet().stream()
				.map((entry) -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
						+ URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8))
				.collect(Collectors.joining("&"));
	}

	/**
	 * Writes the parameters like a browser does when it submits a form.
	 */
	private static void setMultipartContent(HttpRequest.Builder request, Map<String, Object> parameters) throws IOException {
		final String boundary = "tui-" + UUID.randomUUID();
		final List<BodyPublisher> parts = new ArrayList<>();
		for(Map.Entry<String, Object> entry : parameters.entrySet()) {
			final String header = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"";
			if(entry.getValue() instanceof File file) {
				parts.add(BodyPublishers.ofString(header + escape(FormInputFile.INPUT_NAME_PREFIX + entry.getKey())
						+ "\"; filename=\"" + escape(file.getName()) + "\"\r\nContent-Type: application/octet-stream\r\n\r\n"));
				parts.add(BodyPublishers.ofFile(file.toPath()));
				parts.add(BodyPublishers.ofString("\r\n"));
			} else {
				parts.add(BodyPublishers.ofString(header + escape(entry.getKey()) + "\"\r\n\r\n" + entry.getValue() + "\r\n"));
			}
		}
		parts.add(BodyPublishers.ofString("--" + boundary + "--\r\n"));

		request.header("Content-Type", "multipart/form-data; boundary=" + boundary);
		request.POST(BodyPublishers.concat(parts.toArray(new BodyPublisher[0])));
	}

	private static String escape(String name) {
		return name.replace("\"", "%22").replace("\r", "%0D").replace("\n", "%0A");
	}
}
