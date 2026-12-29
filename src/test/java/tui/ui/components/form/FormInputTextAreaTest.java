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

package tui.ui.components.form;

import org.junit.After;
import org.junit.Test;
import tui.html.HTMLNode;
import tui.http.RequestReader;
import tui.http.TUIBackend;
import tui.test.Browser;
import tui.ui.components.Page;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;

public class FormInputTextAreaTest {

	@After
	public void resetPrettyPrint() {
		HTMLNode.PRETTY_PRINT = false; // Shared by all the test classes
	}

	@Test
	public void toHTML() {
		final FormInputTextArea formInputTextArea = new FormInputTextArea("label", "name");

		final HTMLNode htmlNode = formInputTextArea.toHTMLNode();

		HTMLNode.PRETTY_PRINT = true;
		assertEquals("""
				<textarea name="name" placeholder="Text">
				</textarea>
				""", htmlNode.toHTML());
	}

	@Test
	public void textAreaValueShouldBeSubmitted() throws Exception {
		final Form form = new Form("form", "/target");
		form.createInputTextArea("Text", "text");

		final Page page = new Page("textAreaValueShouldBeSubmitted", "/index");
		page.append(form);

		final String expectedValue = "Value\nto\nsubmit";
		final AtomicReference<String> submittedValue = new AtomicReference<>();

		try(final TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.start();
			backend.registerPage(page);
			backend.registerWebService(form.getTarget(), (uri, request, response) -> {
				final RequestReader reader = new RequestReader(request);
				submittedValue.set(reader.getStringParameter("text"));
				return Form.buildSuccessfulSubmissionResponse();
			});

			try(final Browser browser = new Browser(backend.getPort())) {
				browser.open(page.getSource());
				browser.typeFormField(form.getTitle(), "Text", expectedValue);
				browser.submitForm(form.getTitle());
			}
		}

		assertEquals(expectedValue, submittedValue.get());
	}

}