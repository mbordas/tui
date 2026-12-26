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

package tui.ui;

import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WrapsDriver;
import tui.html.HTMLNode;
import tui.test.TestWithBackend;
import tui.ui.components.DownloadButton;
import tui.ui.components.NavButton;
import tui.ui.components.NavLink;
import tui.ui.components.Page;
import tui.ui.components.Paragraph;
import tui.ui.components.Section;
import tui.ui.components.Table;
import tui.ui.components.UIComponent;
import tui.ui.components.form.Form;
import tui.ui.components.layout.Panel;
import tui.ui.components.layout.TabbedFlow;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.utils.TestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Checks that data displayed in a page can't be executed by the browser.
 */
public class XSSTest extends TestWithBackend {

	/** Tries to get out of a text, an attribute (with both kinds of quotes), a textarea and a script. */
	private static final String ATTACK =
			"\\'\"></textarea></title></script><img src=\"x\" onerror=\"window.xss=1\"><script>window.xss=1</script>&lt;";

	private static final List<String> BAD_TARGETS = List.of("javascript:window.xss=1", " JavaScript:window.xss=1",
			"java\nscript:window.xss=1", "\u0001javascript:window.xss=1", "vbscript:x", "data:text/html,<script>alert(1)</script>");

	private static UIComponent buildAttackedComponent() {
		final Panel result = new Panel();
		result.append(new Paragraph("%s", ATTACK));
		result.append(new NavLink(ATTACK, "/page?" + ATTACK));
		result.append(new NavButton(ATTACK, "/page").setParameter("p", ATTACK));
		result.append(new DownloadButton(ATTACK, "/file", ATTACK).setParameter("p", ATTACK));
		result.append(new Section(ATTACK)).append(new Paragraph("content"));

		final Table table = result.append(new Table(ATTACK, List.of(ATTACK)));
		table.append(Map.of(ATTACK, new Paragraph("%s", ATTACK)));

		final Form form = result.append(new Form(ATTACK, "/form"));
		form.createInputString(ATTACK, "text").setInitialValue(ATTACK);
		form.createInputTextArea(ATTACK, "area").setInitialValue(ATTACK);

		result.append(new TabbedFlow()).createTab(ATTACK).append(new Paragraph("content"));

		final SVG svg = result.append(new SVG(100, 100));
		svg.add(new SVGText(0, 10, ATTACK, SVGText.Anchor.START)).withTitle(ATTACK);
		svg.addClickableZone(new SVGRectangle(0, 0, 10, 10), Map.of("p", ATTACK));

		result.setCustomTag(ATTACK);
		return result;
	}

	private static Object execute(WebElement element, String script) {
		return ((JavascriptExecutor) ((WrapsDriver) element).getWrappedDriver()).executeScript(script);
	}

	@Test
	public void componentsInBrowser() {
		TestUtils.assertHTMLProcedure(XSSTest::buildAttackedComponent, (prefix, element) -> {
			assertEquals(prefix, false, execute(element, "return 'xss' in window"));
			assertEquals(prefix, 0L, execute(element, "return document.querySelectorAll('img, body script').length"));

			// The data has to be displayed unchanged
			assertEquals(prefix, ATTACK, element.findElement(By.cssSelector("p .tui-text")).getDomProperty("textContent"));
			assertEquals(prefix, ATTACK, element.findElement(By.tagName("textarea")).getDomProperty("value"));
			assertEquals(prefix, ATTACK, element.findElement(By.cssSelector("input[name='text']")).getDomProperty("value"));
			assertEquals(prefix, ATTACK, element.findElement(By.cssSelector("form input[name='p']")).getDomProperty("value"));
			assertEquals(prefix, ATTACK, execute(element, "return Array.from(document.querySelector('svg text').childNodes)"
					+ ".find(node => node.nodeType === Node.TEXT_NODE).textContent"));
		});
	}

	@Test
	public void badLinksInBrowser() {
		for(String target : BAD_TARGETS.subList(0, 3)) {
			TestUtils.assertHTMLProcedure(() -> {
				final Panel result = new Panel();
				result.append(new NavLink("link", target));
				result.append(new NavButton("button", target));
				result.append(new Form("form", target));
				return result;
			}, (prefix, element) -> {
				assertEquals(prefix, "#", element.findElement(By.tagName("a")).getDomAttribute("href"));
				for(WebElement form : element.findElements(By.tagName("form"))) {
					assertEquals(prefix, "#", form.getDomAttribute("action"));
				}
			});
		}
	}

	@Test
	public void badTargetsAreReplaced() {
		for(String target : BAD_TARGETS) {
			assertEquals("<a href=\"#\"></a>", new HTMLNode("a").setAttribute("href", target).toHTML().trim());
			assertEquals("<form action=\"#\"></form>", new HTMLNode("form").setAttribute("action", target).toHTML().trim());
		}
		for(String target : List.of("/page", "page.html", "#anchor", "https://example.org/a?b=javascript:c", "mailto:a@example.org")) {
			assertEquals("<a href=\"" + target + "\"></a>", new HTMLNode("a").setAttribute("href", target).toHTML().trim());
		}
	}

	@Test
	public void pageTitleAndSessionParametersInBrowser() {
		final Page page = new Page(ATTACK, "/index");
		page.setSessionParameter("param", ATTACK);
		page.setSessionParameter("a'};window.xss=1;//", "\n\r\u2028");
		page.append(new Paragraph("content"));
		startAndBrowse(page);
		m_browser.assertNoScriptErrors();

		final WebElement body = m_browser.getParagraphs().get(0);
		assertEquals(false, execute(body, "return 'xss' in window"));
		assertEquals(ATTACK, execute(body, "return window.eval('SESSION_PARAMS')['param']"));
		assertEquals("\n\r\u2028", execute(body, "return window.eval('SESSION_PARAMS')[\"a'};window.xss=1;//\"]"));
		assertEquals(ATTACK, m_browser.getTitle());
	}

	@Test
	public void styleInBrowser() {
		TestUtils.assertHTMLProcedure(() -> {
			final Paragraph result = new Paragraph("content");
			result.customStyle().hover().setBackgroundColor("red\");window.xss=1;//");
			result.customStyle().setBackgroundColor("blue\"><img src=x onerror=window.xss=1>");
			return result;
		}, (prefix, element) -> {
			execute(element, "document.querySelectorAll('[onmouseover]').forEach(e => { e.onmouseover(); e.onmouseout(); })");
			assertNotNull(prefix, element.getDomAttribute("onmouseover"));
			assertEquals(prefix, false, execute(element, "return 'xss' in window"));
			assertEquals(prefix, 0L, execute(element, "return document.querySelectorAll('img').length"));
		});
	}

	@Test
	public void nodeIsEscaped() {
		final HTMLNode node = new HTMLNode("p").setAttribute("title", "\"'<&").setText("<b>\"'&amp;</b>\nend");
		assertEquals("<p title=\"&quot;'&lt;&amp;\">&lt;b&gt;\"'&amp;amp;&lt;/b&gt;<br/>end</p>", node.toHTML().trim());

		node.setDecorateAttributesWithSimpleQuotes(true);
		assertTrue(node.toHTML(), node.toHTML().startsWith("<p title='\"&#39;&lt;&amp;'>"));
	}

	@Test
	public void scriptsAndStylesAreNotEscaped() {
		assertFalse(new HTMLNode("script").setText("a && b < c").toHTML().contains("&amp;"));
		assertFalse(new HTMLNode("style").setText("a > b { }").toHTML().contains("&gt;"));
	}
}
