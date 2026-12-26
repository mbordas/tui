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

package tui.ui.components.svg;

import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import tui.ui.UIConfigurationException;
import tui.utils.TestUtils;

import java.awt.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class SVGIconSetTest {

	private static SVGIconSet parse(String svgContent) {
		try {
			return SVGIconSet.fromStream(new ByteArrayInputStream(
					("<svg xmlns=\"http://www.w3.org/2000/svg\">" + svgContent + "</svg>").getBytes(StandardCharsets.UTF_8)));
		} catch(IOException e) {
			throw new RuntimeException(e);
		}
	}

	private static void assertRejected(String expectedMessagePart, String svgContent) {
		final UIConfigurationException e = assertThrows(UIConfigurationException.class, () -> parse(svgContent));
		assertTrue(e.getMessage(), e.getMessage().contains(expectedMessagePart));
	}

	private static String toHTML(SVG svg) {
		return svg.toHTMLNode().toHTML().replaceAll("\\n\\s*", "");
	}

	@Test
	public void defaultSet() {
		final SVGIconSet icons = SVGIconSet.defaultSet();
		assertEquals(159, icons.getNames().size());
		assertEquals("menu", icons.getNames().iterator().next());
		for(String name : icons.getNames()) {
			final SVG svg = icons.get(name);
			assertEquals(name, 24, svg.getWidth_px());
			assertEquals(name, 24, svg.getHeight_px());
			assertTrue(name, toHTML(svg).matches(".*<(path|circle|rect) .*"));
		}
	}

	@Test
	public void attributesAreKeptAsIs() {
		final String html = toHTML(SVGIconSet.defaultSet().get("search", 16, Color.RED));
		assertTrue(html, html.startsWith("<svg width=\"16\" height=\"16\" viewBox=\"0 0 24 24\"><g "));
		assertTrue(html, html.contains("stroke=\"currentColor\""));
		assertTrue(html, html.contains("stroke-linecap=\"round\""));
		assertTrue(html, html.contains("style=\"stroke-width:var(--icon-stroke,2);color:#ff0000\""));
		assertTrue(html, html.contains("d=\"M16 16l4.5 4.5\""));
		assertFalse(html, html.contains("display:"));
	}

	@Test
	public void iconsAreIndependent() {
		final SVGIconSet icons = SVGIconSet.defaultSet();
		final SVG red = icons.get("home", 24, Color.RED);
		red.add(new SVGCircle(1, 1, 1));
		final SVG other = icons.get("home");
		assertNotSame(red, other);
		assertFalse(toHTML(other).contains("color:"));
		assertFalse(toHTML(other).contains("<circle"));
	}

	@Test
	public void proportionsAreKept() {
		final SVG svg = parse("<symbol id='a' viewBox='0 0 48 24'><g><line x1='1' y1='1' x2='2' y2='2'/></g></symbol>").get("a", 12);
		assertEquals(24, svg.getWidth_px());
		assertEquals(12, svg.getHeight_px());
		assertTrue(toHTML(svg).contains("<g><g><line "));
	}

	@Test
	public void unknownIcon() {
		final UIConfigurationException e = assertThrows(UIConfigurationException.class,
				() -> SVGIconSet.defaultSet().get("unknown"));
		assertTrue(e.getMessage(), e.getMessage().startsWith("No icon named 'unknown'"));
		assertFalse(SVGIconSet.defaultSet().contains("unknown"));
		assertTrue(SVGIconSet.defaultSet().contains("home"));
	}

	@Test
	public void badSprites() {
		final String start = "<symbol id='a' viewBox='0 0 24 24'>";
		assertRejected("no <symbol>", "");
		assertRejected("has no id", "<symbol viewBox='0 0 24 24'/>");
		assertRejected("same id 'a'", start + "</symbol>" + start + "</symbol>");
		assertRejected("viewBox", "<symbol id='a'/>");
		assertRejected("viewBox", "<symbol id='a' viewBox='0 0 24 0'/>");
		assertRejected("<script>", start + "<script>alert(1)</script></symbol>");
		assertRejected("'onclick'", start + "<path onclick='alert(1)' d='M0 0'/></symbol>");
		assertRejected("'d'", start + "<path d='&quot;&gt;&lt;script&gt;'/></symbol>");
		assertRejected("'fill'", start + "<path fill='url(#gradient)'/></symbol>");
		assertRejected("Invalid SVG document", "<symbol>");
	}

	@Test
	public void doctypeIsRejected() {
		final String document = "<!DOCTYPE svg [<!ENTITY e SYSTEM 'file:///etc/passwd'>]><svg>&e;</svg>";
		assertThrows(UIConfigurationException.class,
				() -> SVGIconSet.fromStream(new ByteArrayInputStream(document.getBytes(StandardCharsets.UTF_8))));
	}

	@Test
	public void sources() {
		assertEquals(SVGIconSet.defaultSet().getNames(),
				SVGIconSet.fromFile(Path.of("src/main/resources/icons/sprite.svg")).getNames());
		assertThrows(UIConfigurationException.class, () -> SVGIconSet.fromResource("icons/missing.svg"));
	}

	/**
	 * Checks what the browser really draws, with the HTML of the page then with the Javascript refresh.
	 */
	@Test
	public void inBrowser() {
		TestUtils.assertHTMLProcedure(() -> SVGIconSet.defaultSet().get("search", 16, Color.RED), (prefix, element) -> {
			assertEquals(prefix, "0 0 24 24", element.getDomAttribute("viewBox"));
			assertEquals(prefix, 16, element.getSize().getWidth());
			assertEquals(prefix, 16, element.getSize().getHeight());

			final List<WebElement> paths = element.findElements(By.tagName("path"));
			assertEquals(prefix, 1, paths.size());
			assertEquals(prefix, 1, element.findElements(By.tagName("circle")).size());
			assertEquals(prefix, "rgb(255, 0, 0)", paths.get(0).getCssValue("stroke"));
			assertEquals(prefix, "none", paths.get(0).getCssValue("fill"));
			assertEquals(prefix, "round", paths.get(0).getCssValue("stroke-linecap"));
		});
	}
}
