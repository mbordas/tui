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

package tui.docs;

import tui.http.RequestReader;
import tui.ui.components.List;
import tui.ui.components.Page;
import tui.ui.components.Paragraph;
import tui.ui.components.Section;

public class TUIDocsBackend extends Page {

	public TUIDocsBackend() {
		super("Backend", "backend.html");

		final Section chapter = appendSection("Backend");

		chapter.appendParagraph("TUI is meant to be used with your own backend: it builds the content of the responses, and your backend"
				+ " serves them. The class TUIBackend is only provided to explore TUI easily.");

		createTUIBackendSection(chapter);
		createRequestSizeSection(chapter);
	}

	private static void createTUIBackendSection(Section chapter) {
		final Section section = chapter.createSubSection("TUIBackend");

		section.appendParagraph("TUIBackend is a small web server, ready to run your first pages and your tests:");
		section.append(new CodeParagraph("""
				TUIBackend backend = new TUIBackend(8000);
				backend.registerPage(page);
				backend.registerWebService("/paragraph",
					(uri, request, response) -> new Paragraph("Updated text").toJsonMap());
				backend.start();"""));
		section.appendParagraph("It serves:");
		section.append(new List(false))
				.append(new Paragraph.Text("the pages, with registerPage or registerPageService"))
				.append(new Paragraph.Text("the updated components in JSON format, with registerWebService"))
				.append(new Paragraph.Text("the files, with registerFileService"))
				.append(new Paragraph.Text("the CSS and the Javascript of TUI, which need no registration"));
		section.appendParagraph("It has neither authentication nor HTTPS, so it is not designed for production.");
	}

	private static void createRequestSizeSection(Section chapter) {
		final Section section = chapter.createSubSection("Limiting the size of JSON requests");

		section.appendParagraph("In your web services, a RequestReader gives access to the parameters sent by the page. It loads the JSON"
				+ " content in memory, that is why the size of this content is limited. The default limit is %d bytes (1 MB).",
				RequestReader.DEFAULT_MAX_REQUEST_SIZE_BYTES);
		section.appendParagraph("To change it in your own backend, set an attribute on the request before creating the RequestReader."
				+ " When the limit is exceeded, a warning is logged and a RequestTooLargeException is thrown. Your backend should then"
				+ " answer with the HTTP status 413:");
		section.append(new CodeParagraph("""
				// HttpServletRequest request, HttpServletResponse response
				request.setAttribute(RequestReader.ATTRIBUTE_MAX_REQUEST_SIZE, 5 * 1024 * 1024); // 5 MB
				try {
					RequestReader reader = new RequestReader(request);
					String name = reader.getStringParameter("name");
					// ...
				} catch(RequestTooLargeException e) {
					response.setStatus(413);
				}"""));
		section.appendParagraph("The best place to set this attribute is a code shared by all your web services, like a servlet filter."
				+ " It stays in the server's memory: it is neither an HTTP header nor a parameter, so the client can't change it.");
		section.appendParagraph("With TUIBackend, the attribute and the HTTP status are already managed. You only have to configure the"
				+ " limit:");
		section.append(new CodeParagraph("backend.setMaxRequestSize_bytes(5 * 1024 * 1024);"));
		section.appendParagraph("This limit doesn't apply to multipart requests, which are used by the forms and to upload files.");
	}
}
