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

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import tui.http.RequestReader;
import tui.http.TUIBackend;
import tui.json.JsonMap;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class TestHTTPClientTest {

	private static final String TEXT = "é & = + % \" 😀";

	@Rule
	public final TemporaryFolder m_folder = new TemporaryFolder();

	@Test
	public void sendParameters() throws Exception {
		try(TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.registerWebService("/service", (uri, request, response) ->
					new JsonMap(null).setAttribute("result", new RequestReader(request).getStringParameter("text")));
			backend.start();
			final TestHTTPClient client = new TestHTTPClient("localhost", backend.getPort());

			final String expected = new JsonMap(null).setAttribute("result", TEXT).toJson();
			assertEquals(expected, client.callBackend("/service", Map.of("text", TEXT), false));
			assertEquals(expected, client.callBackend("/service", Map.of("text", TEXT), true));
		}
	}

	@Test
	public void sendFile() throws Exception {
		final byte[] content = new byte[100_000];
		for(int i = 0; i < content.length; i++) {
			content[i] = (byte) i;
		}
		final File file = m_folder.newFile("été.bin");
		Files.write(file.toPath(), content);
		final ByteArrayOutputStream received = new ByteArrayOutputStream();

		try(TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.registerWebService("/upload", (uri, request, response) -> {
				try(InputStream input = new RequestReader(request).getFileInputStream("file")) {
					input.transferTo(received);
				}
				return new JsonMap(null);
			});
			backend.start();

			new TestHTTPClient("localhost", backend.getPort()).callBackend("/upload", Map.of("file", file), true);
		}
		assertArrayEquals(content, received.toByteArray());
	}

	@Test
	public void download() throws Exception {
		try(TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.registerFileService("/file", (uri, request, response) -> response.getOutputStream()
					.write((request.getMethod() + request.getParameter("text")).getBytes(StandardCharsets.UTF_8)));
			backend.registerFileService("/redirect", (uri, request, response) -> response.sendRedirect("/file?text=redirected"));
			backend.start();
			final TestHTTPClient client = new TestHTTPClient("localhost", backend.getPort());

			assertEquals("GET" + TEXT, download(client, "/file", Map.of("text", TEXT), false));
			assertEquals("GET" + TEXT, download(client, "/file?other=1", Map.of("text", TEXT), false));
			assertEquals("POST" + TEXT, download(client, "/file", Map.of("text", TEXT), true));

			assertEquals("GETredirected", download(client, "/redirect", Map.of(), false));
			assertThrows(IOException.class, () -> download(client, "/redirect", Map.of(), true));
		}
	}

	@Test
	public void errors() throws Exception {
		final TestHTTPClient client;
		try(TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.start();
			client = new TestHTTPClient("localhost", backend.getPort());

			assertEquals("HTTP error 404",
					assertThrows(TestExecutionException.class, () -> client.callBackend("/unknown", null, false)).getMessage());
			assertEquals("HTTP error 404",
					assertThrows(IOException.class, () -> download(client, "/unknown", Map.of(), false)).getMessage());
		}
		// The server is stopped
		assertThrows(TestExecutionException.class, () -> client.callBackend("/unknown", Map.of(), false));
	}

	private static String download(TestHTTPClient client, String target, Map<String, Object> parameters, boolean multipart)
			throws IOException {
		final ByteArrayOutputStream output = new ByteArrayOutputStream();
		client.download(target, parameters, output, multipart);
		return output.toString(StandardCharsets.UTF_8);
	}
}
