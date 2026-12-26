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

package tui.ui.components;

import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WrapsDriver;
import org.openqa.selenium.support.ui.WebDriverWait;
import tui.html.HTMLFetchErrorMessage;
import tui.test.Browser;
import tui.utils.TestUtils;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DownloadButtonTest {

	@Test
	public void html() {
		final DownloadButton downloadButton = new DownloadButton("Label", "/target", "default_file_name.txt");

		TestUtils.assertHTMLProcedure(() -> downloadButton, (prefix, webElement) -> {
			Assert.assertEquals(prefix, "button", webElement.getTagName());
			assertTrue(prefix, Browser.getClasses(webElement).contains(DownloadButton.HTML_CLASS));
			Assert.assertEquals(prefix, "Label", webElement.getText());
			Assert.assertEquals(prefix, "/target", webElement.getAttribute("target"));
			Assert.assertEquals(prefix, "default_file_name.txt", webElement.getAttribute("downloadName"));
			Assert.assertEquals(prefix, "downloadFromButton(this)", webElement.getAttribute("onClick"));
		});
	}

	@Test
	public void errorIsDisplayedUntilNextAttempt() {
		TestUtils.assertHTMLProcedure(() -> new DownloadButton("Label", "/unknown", "file.txt"), (prefix, button) -> {
			final WebDriver driver = ((WrapsDriver) button).getWrappedDriver();
			final JavascriptExecutor executor = (JavascriptExecutor) driver;
			final WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));
			final By errorLocator = By.className(HTMLFetchErrorMessage.HTML_CLASS_ERROR_ELEMENT);

			button.click();
			wait.until(d -> !button.findElements(errorLocator).isEmpty() && button.findElement(errorLocator).isDisplayed());
			assertEquals(prefix, "Error: HTTP error, status = 404", button.findElement(errorLocator).getText());

			// Next attempt is successful. The browser's functions are replaced so that no file is written on the disk.
			executor.executeScript("""
					window.originalFetch = window.fetch;
					window.originalClick = HTMLAnchorElement.prototype.click;
					window.fetch = () => Promise.resolve(new Response('content'));
					HTMLAnchorElement.prototype.click = function() { window.downloadedName = this.download; };""");
			button.click();
			wait.until(d -> "file.txt".equals(executor.executeScript("return window.downloadedName")));
			assertFalse(prefix, button.findElement(errorLocator).isDisplayed());
			assertEquals(prefix, "Label", button.getText());
			assertEquals(prefix, 1, button.findElements(errorLocator).size());

			executor.executeScript("""
					window.fetch = window.originalFetch;
					HTMLAnchorElement.prototype.click = window.originalClick;
					delete window.downloadedName;""");
		});
	}

}
