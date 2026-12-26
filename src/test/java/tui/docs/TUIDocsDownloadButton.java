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

import tui.ui.components.DownloadButton;
import tui.ui.components.Page;
import tui.ui.components.Section;

public class TUIDocsDownloadButton extends Page {

	public TUIDocsDownloadButton() {
		super("DownloadButton", "downloadbutton.html");

		final Section chapter = appendSection("DownloadButton");
		chapter.appendParagraph("The DownloadButton downloads a file from the backend, without leaving the page. It takes 3 parameters: the"
				+ " label, the address of the service that provides the file, and the name given to the downloaded file.");
		chapter.append(new CodeParagraph("""
				DownloadButton button = new DownloadButton("Download report", "/report", "report.csv");
				button.setParameter("year", "2026");"""));
		chapter.appendParagraph("Produces:");
		chapter.append(new DownloadButton("Download report", "/report", "report.csv"))
				.setParameter("year", "2026")
				.customStyle().setWidthFitContent();
		chapter.appendParagraph("which does not work here because this documentation is static: there is no backend to provide the file.");

		createBackendSection(chapter);
		createStyleSection(chapter);
		createTestSection(chapter);
	}

	private static void createBackendSection(Section chapter) {
		final Section section = chapter.createSubSection("Providing the file");
		section.appendParagraph("The button sends a POST request, with its own parameters and the session parameters of the page. When a"
				+ " parameter is defined in both, the session's value is sent. Your backend reads them with a RequestReader, then writes"
				+ " the content of the file in the response:");
		section.append(new CodeParagraph("""
				// HttpServletRequest request, HttpServletResponse response
				RequestReader reader = new RequestReader(request);
				String csv = buildReport(reader.getIntParameter("year"));
				response.setContentType("text/csv;charset=utf-8"); // must be set before writing the content
				response.getOutputStream().write(csv.getBytes(StandardCharsets.UTF_8));"""));
		section.appendParagraph("With TUIBackend, put this code in a service registered with registerFileService:");
		section.append(new CodeParagraph("""
				backend.registerFileService("/report", (uri, request, response) -> { [...] });"""));
		section.appendParagraph("If the backend answers with an error, nothing is downloaded and the error is only visible in the browser's"
				+ " console.");
	}

	private static void createStyleSection(Section chapter) {
		final Section section = chapter.createSubSection("Style");
		section.appendParagraph("You can customize the layout of one button:");
		section.append(new CodeParagraph("button.customStyle().setWidthFitContent();"));
		section.appendParagraph("or the style of all the download buttons, for example to change the icon and its color:");
		section.append(new CodeParagraph("""
				Style style = new Style();
				style.downloadButton().layout().setIcon(SVGIconSet.defaultSet().get("file-text", 16, Color.BLUE));"""));
		section.appendParagraph("The icon is a CSS image: it doesn't follow the color of the text, so always give it a color.");
	}

	private static void createTestSection(Section chapter) {
		final Section section = chapter.createSubSection("Automated testing");
		section.appendParagraph("The TClient finds the button by its label, and downloads the file into a directory:");
		section.append(new CodeParagraph("""
				File file = client.getDownloadButton("Download report").downloadIntoDir(directory);"""));
	}
}
