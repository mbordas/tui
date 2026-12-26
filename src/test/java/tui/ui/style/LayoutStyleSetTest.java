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

package tui.ui.style;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openqa.selenium.WebElement;
import tui.html.HTMLNode;
import tui.http.TUIBackend;
import tui.test.Browser;
import tui.ui.components.Paragraph;
import tui.ui.components.layout.Panel;
import tui.utils.TUIColors;
import tui.utils.TestUtils;

import java.awt.*;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;

public class LayoutStyleSetTest {

	@BeforeClass
	public static void beforeClass() {
		HTMLNode.PRETTY_PRINT = true;
	}

	@AfterClass
	public static void afterClass() {
		HTMLNode.PRETTY_PRINT = false;
	}

	@Test
	public void nominalToCSS() {
		final LayoutStyleSet layoutStyleSet = new LayoutStyleSet();
		layoutStyleSet.setWidth_px(50);

		assertEquals("span { width:50px; }", layoutStyleSet.toCSS("span"));
	}

	@Test
	public void nominalApplyToHTMLNode() {
		final LayoutStyleSet layoutStyleSet = new LayoutStyleSet();
		layoutStyleSet.setWidth_px(50);

		final HTMLNode node = new HTMLNode("span");
		layoutStyleSet.apply(node);

		assertEquals("<span style=\"width:50px;\"></span>\n", node.toHTML());
	}

	@Test
	public void hoverToCSS() {
		final LayoutStyleSet layoutStyleSet = new LayoutStyleSet();
		layoutStyleSet.setWidth_px(50);
		layoutStyleSet.hover().setWidth_px(60);

		assertEquals("span { width:50px; } span:hover { width:60px; }", layoutStyleSet.toCSS("span"));
	}

	@Test
	public void hoverApplyToHTMLNode() {
		final LayoutStyleSet layoutStyleSet = new LayoutStyleSet();
		layoutStyleSet.setWidth_px(50);
		layoutStyleSet.hover().setWidth_px(60);

		final HTMLNode node = new HTMLNode("span");
		layoutStyleSet.apply(node);

		assertEquals(
				"<span style=\"width:50px;\" onmouseover=\"this.style.setProperty('width','60px');\" onmouseout=\"this.style.setProperty('width','50px');\"></span>\n",
				node.toHTML());
	}

	@Test
	public void hoverInABrowser() {

		final TestUtils.UpdatablePage pageWithUpdatablePanel = TestUtils.createPageWithUpdatablePanel();

		final Consumer<Panel> appendTextWithHoverStyle = panel -> {
			panel.setSource(pageWithUpdatablePanel.panel().getSource());
			final Paragraph paragraph = panel.append(new Paragraph("Text to hover"));
			paragraph.customStyle().setBackgroundColor(Color.GRAY);
			paragraph.customStyle().hover().setBackgroundColor(Color.ORANGE);
		};

		appendTextWithHoverStyle.accept(pageWithUpdatablePanel.panel());

		try(final TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort())) {
			backend.registerPage(pageWithUpdatablePanel.page());
			backend.registerWebService(pageWithUpdatablePanel.panel().getSource(), (uri, request, response) -> {
				final tui.ui.components.layout.Panel result = new Panel();
				appendTextWithHoverStyle.accept(result);
				return result.toJsonMap();
			});
			backend.start();

			try(final Browser browser = new Browser(backend.getPort())) {
				browser.open(pageWithUpdatablePanel.page().getSource());

				for(String prefix : new String[] { "page loaded", "refreshed once", "refreshed twice" }) {
					// moving the mouse over the button to ensure that the hovering is not active on the text
					final WebElement refreshButton = browser.getRefreshButton(pageWithUpdatablePanel.button().getLabel());
					browser.moveTo(refreshButton);

					final WebElement paragraphElement = browser.getParagraphsWithText().iterator().next();

					// Testing the text without hovering
					assertEquals(prefix, TUIColors.toCSSRGBAsSelenium(Color.GRAY), paragraphElement.getCssValue("background-color"));
					// Testing the text with hovering
					browser.moveTo(paragraphElement);
					assertEquals(prefix, TUIColors.toCSSRGBAsSelenium(Color.ORANGE), paragraphElement.getCssValue("background-color"));

					browser.clickRefreshButton(pageWithUpdatablePanel.button().getLabel()); // forcing refresh with backend
				}

			}
		} catch(Exception e) {
			throw new RuntimeException(e);
		}
	}

}