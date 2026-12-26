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

import org.eclipse.jetty.http.HttpStatus;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.handler.AbstractHandler;
import org.eclipse.jetty.server.handler.ErrorHandler;
import org.jetbrains.annotations.NotNull;
import tui.html.HTMLConstants;
import tui.json.JsonObject;
import tui.ui.UIConfigurationException;
import tui.ui.components.Page;
import tui.ui.style.Style;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TUIBackend implements AutoCloseable {

	private static final Logger LOG = Logger.getLogger(TUIBackend.class.getName());

	public static final String PATH_TO_CSS = "/css/tui.css";
	public static final String PATH_TO_SCRIPT = "/js/tui.js";

	// The range avoids ports that need root privileges and those that Linux uses for outgoing connections (from 32768 by default).
	static final int MIN_RANDOM_PORT = 20_000;
	static final int MAX_RANDOM_PORT = 32_000;
	static final int MAX_PORT_ATTEMPTS = 50;

	private Server m_server;
	private Style m_style = new Style();
	private int m_httpPort;
	private volatile int m_maxRequestSize_bytes = RequestReader.DEFAULT_MAX_REQUEST_SIZE_bytes;
	private volatile long m_maxUploadSize_bytes = RequestReader.DEFAULT_MAX_UPLOAD_SIZE_bytes;

	private final Map<String, TUIWebService> m_webServices = new HashMap<>();
	private final Map<String, TUIPageService> m_pageServices = new HashMap<>();
	private final Map<String, TUIFileService> m_fileServices = new HashMap<>();

	private int m_successfulResponses = 0;
	private int m_erroneousResponses = 0;

	public TUIBackend() {
	}

	public TUIBackend(int port) {
		m_httpPort = port;
	}

	/**
	 * Picks a random port and checks that it is available. When it is not, another one is tried, up to {@link #MAX_PORT_ATTEMPTS} times.
	 *
	 * @throws NoAvailablePortException When no available port has been found.
	 */
	public static int findAvailablePort() {
		return findAvailablePort(() -> ThreadLocalRandom.current().nextInt(MIN_RANDOM_PORT, MAX_RANDOM_PORT + 1), MAX_PORT_ATTEMPTS);
	}

	static int findAvailablePort(IntSupplier candidates, int maxAttempts) {
		IOException lastError = null;
		for(int attempt = 0; attempt < maxAttempts; attempt++) {
			final int port = candidates.getAsInt();
			try(ServerSocket ignored = new ServerSocket(port)) {
				return port;
			} catch(IOException e) {
				lastError = e;
			}
		}
		throw new NoAvailablePortException(maxAttempts, lastError);
	}

	public int getPort() {
		return m_httpPort;
	}

	public String sourceToURI(String source) {
		return String.format("http://localhost:%d%s", getPort(), source);
	}

	public void start(int port) throws Exception {
		m_httpPort = port;
		start();
	}

	public void start() throws Exception {
		m_server = new Server(m_httpPort);
		hideTechnicalDetails(m_server);
		m_server.setHandler(new AbstractHandler() {
			@Override
			public void handle(String s, Request request, HttpServletRequest httpServletRequest, HttpServletResponse response)
					throws IOException {
				final String uri = request.getRequestURI();
				LOG.log(Level.INFO, String.format("URI: %s", uri));
				// Gives the backend's configuration to the RequestReader, which only knows the request. These attributes stay in the
				// server's memory: they are not part of the HTTP request, so the client can neither see them nor change them.
				request.setAttribute(RequestReader.ATTRIBUTE_MAX_REQUEST_SIZE_bytes, m_maxRequestSize_bytes);
				request.setAttribute(RequestReader.ATTRIBUTE_MAX_UPLOAD_SIZE_bytes, m_maxUploadSize_bytes);

				if(m_fileServices.containsKey(uri)) {
					try {
						final TUIFileService fileService = m_fileServices.get(uri);
						fileService.handle(uri, request, response);
						response.setStatus(200);
						request.setHandled(true);
						m_successfulResponses++;
					} catch(Throwable t) {
						respondServiceError(request, response, t);
					}
				} else if(m_pageServices.containsKey(uri)) {
					final TUIPageService pageService = m_pageServices.get(uri);
					try {
						final String format = httpServletRequest.getParameter("format");
						final Page page = pageService.handle(uri, request);
						if(page == null) {
							respondNotFound(request, response);
							return;
						}
						if("json".equals(format)) {
							final String json = page.toJsonMap().toJson();
							response.setContentType(HTMLConstants.JSON_CONTENT_TYPE);
							response.getWriter().write(json);
						} else {
							final String html = page.toHTMLNode(new Page.Resource(true, PATH_TO_CSS),
									new Page.Resource(true, PATH_TO_SCRIPT)).toHTML();
							response.setContentType(HTMLConstants.HTML_CONTENT_TYPE);
							response.getWriter().write(html);
						}

						response.setStatus(200);
						request.setHandled(true);
						m_successfulResponses++;
					} catch(Throwable t) {
						respondServiceError(request, response, t);
					}
				} else if(m_webServices.containsKey(uri)) {
					final TUIWebService webService = m_webServices.get(uri);
					try {
						final JsonObject node = webService.handle(uri, request, response);
						final String json = node.toJson();
						response.setContentType(HTMLConstants.JSON_CONTENT_TYPE);
						response.getWriter().write(json);
						response.setStatus(200);
						request.setHandled(true);
						m_successfulResponses++;
					} catch(Throwable t) {
						respondServiceError(request, response, t);
					}
				} else if(PATH_TO_SCRIPT.equals(uri)) {
					respondWithTextResource(request, response, "js/tui.js", HTMLConstants.JAVASCRIPT_CONTENT_TYPE);
				} else if(PATH_TO_CSS.equals(uri)) {
					response.setContentType(HTMLConstants.CSS_CONTENT_TYPE);
					response.getWriter().write(m_style.toCSS());
					response.setStatus(200);
					request.setHandled(true);
					m_successfulResponses++;
				} else if("/favicon.ico".equals(uri)) {
					respondWithBinaryResource(request, response, "favicon.ico", HTMLConstants.FAVICON_CONTENT_TYPE);
				} else {
					respondNotFound(request, response);
				}
			}

			private void respondServiceError(Request request, HttpServletResponse response, Throwable t) {
				if(t instanceof RequestTooLargeException) {
					response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE); // Already logged by the RequestReader
				} else {
					LOG.log(Level.SEVERE, t.getMessage(), t);
					response.setStatus(500);
				}
				request.setHandled(true);
				m_erroneousResponses++;
			}

			private void respondNotFound(Request request, HttpServletResponse response) throws IOException {
				LOG.log(Level.WARNING, String.format("No page found at: %s", request.getRequestURI()));
				response.setStatus(HttpServletResponse.SC_NOT_FOUND);
				writeSimpleErrorPage(response, "Page not found");
				request.setHandled(true);
				m_erroneousResponses++;
			}

			private void respondWithTextResource(Request request, HttpServletResponse response, String resourcePath, String contentType) {
				response.setContentType(contentType);
				try {
					final String content;
					try(InputStream is = ClassLoader.getSystemClassLoader().getResourceAsStream(resourcePath)) {
						assert is != null;
						content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
					}
					response.getWriter().write(content);
					response.setStatus(200);
					request.setHandled(true);
					m_successfulResponses++;
				} catch(IOException e) {
					e.printStackTrace();
					response.setStatus(500);
					request.setHandled(true);
					m_erroneousResponses++;
				}
			}

			private void respondWithBinaryResource(Request request, HttpServletResponse response, String resourcePath, String contentType) {
				response.setContentType(contentType);
				try {
					final ServletOutputStream outputStream = response.getOutputStream();
					try(InputStream is = ClassLoader.getSystemClassLoader().getResourceAsStream(resourcePath)) {
						assert is != null;
						outputStream.write(is.readAllBytes());
					}
					response.setStatus(200);
					request.setHandled(true);
					m_successfulResponses++;
				} catch(IOException e) {
					e.printStackTrace();
					response.setStatus(500);
					request.setHandled(true);
					m_erroneousResponses++;
				}
			}
		});
		LOG.info("Starting WebServer @port " + m_httpPort);
		m_server.start();
		LOG.log(Level.INFO, String.format("Web server listening on :%d", m_httpPort));
	}

	/**
	 * By default, Jetty sends its version in the headers, and the stack trace in its error pages.
	 */
	private static void hideTechnicalDetails(Server server) {
		for(Connector connector : server.getConnectors()) {
			final HttpConnectionFactory connectionFactory = connector.getConnectionFactory(HttpConnectionFactory.class);
			if(connectionFactory != null) {
				connectionFactory.getHttpConfiguration().setSendServerVersion(false);
			}
		}
		server.setErrorHandler(new ErrorHandler() {
			@Override
			protected void generateAcceptableResponse(Request baseRequest, HttpServletRequest request, HttpServletResponse response,
					int code, String message) throws IOException {
				writeSimpleErrorPage(response, HttpStatus.getMessage(code));
				baseRequest.setHandled(true);
			}
		});
	}

	/**
	 * @param message Written as is in the page: it must not contain any data coming from the request.
	 */
	private static void writeSimpleErrorPage(HttpServletResponse response, String message) throws IOException {
		response.setContentType(HTMLConstants.HTML_CONTENT_TYPE);
		response.getWriter().write(String.format("<!DOCTYPE html><html><head><title>%1$s</title></head><body><h1>%1$s</h1></body></html>", message));
	}

	public void stop() throws Exception {
		LOG.info("Stopping web server...");
		if(m_server != null) {
			try {
				m_server.stop();
			} catch(Exception t) {
				LOG.log(Level.SEVERE, t.getMessage(), t);
				throw t;
			}
		}
		LOG.info("Web server stopped");
	}

	public int getErroneousResponses() {
		return m_erroneousResponses;
	}

	public void registerWebService(String path, TUIWebService service) {
		m_webServices.put(path, service);
	}

	public void registerPageService(@NotNull String path, TUIPageService service) {
		m_pageServices.put(path, service);
	}

	/**
	 * Limits the size of what a {@link RequestReader} accepts to load in memory: the JSON content, or all the text fields of a form.
	 * Beyond, the request is rejected with the HTTP status 413. Default is {@link RequestReader#DEFAULT_MAX_REQUEST_SIZE_bytes}.
	 * For the files, see {@link #setMaxUploadSize_bytes(long)}.
	 */
	public void setMaxRequestSize_bytes(int maxSize_bytes) {
		if(maxSize_bytes <= 0) {
			throw new IllegalArgumentException("The maximum size of a request must be positive: " + maxSize_bytes);
		}
		m_maxRequestSize_bytes = maxSize_bytes;
	}

	/**
	 * Limits the size of a whole form, including its files. Beyond, the request is rejected with the HTTP status 413. Default is
	 * {@link RequestReader#DEFAULT_MAX_UPLOAD_SIZE_bytes}.
	 */
	public void setMaxUploadSize_bytes(long maxSize_bytes) {
		if(maxSize_bytes <= 0) {
			throw new IllegalArgumentException("The maximum size of an upload must be positive: " + maxSize_bytes);
		}
		m_maxUploadSize_bytes = maxSize_bytes;
	}

	public void setStyle(Style style) {
		m_style = style;
	}

	public void registerFileService(String path, TUIFileService service) {
		m_fileServices.put(path, service);
	}

	public void registerResourceService(String path, byte[] content, String contentType) {
		m_fileServices.put(path, (uri, request, response) -> {
			try(InputStream input = new ByteArrayInputStream(content)) {
				respondWithContent(response, input, contentType);
			}
		});
	}

	public void registerFileService(String path, File file, String contentType) {
		m_fileServices.put(path, (uri, request, response) -> {
			try(InputStream input = new FileInputStream(file)) {
				respondWithContent(response, input, contentType);
			}
		});
	}

	public void registerResourceFileService(String path, String resourcePath, String contentType) {
		m_fileServices.put(path, (uri, request, response) -> {
			try(InputStream input = ClassLoader.getSystemClassLoader().getResourceAsStream(resourcePath)) {
				assert input != null;
				respondWithContent(response, input, contentType);
			}
		});
	}

	private static void respondWithContent(HttpServletResponse response, InputStream content, String contentType) throws IOException {
		// The headers have to be set first: they are ignored once the content has been sent.
		response.setContentType(contentType);
		response.setHeader("X-Content-Type-Options", "nosniff"); // The browser must not guess another type from the content
		try(OutputStream out = response.getOutputStream()) {
			content.transferTo(out);
		}
	}

	public void registerPage(Page page) {
		if(page.getSource() == null) {
			throw new UIConfigurationException("Unable to register page '%s' on backend without source.", page.getTitle());
		}
		registerPageService(page.getSource(), (uri, request) -> page);
	}

	@Override
	public void close() throws Exception {
		stop();
	}

	public static class NoAvailablePortException extends RuntimeException {
		NoAvailablePortException(int attempts, IOException lastError) {
			super(String.format("Unable to find an available port for the backend after %d attempts.", attempts), lastError);
		}
	}
}
