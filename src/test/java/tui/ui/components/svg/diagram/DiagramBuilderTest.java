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

package tui.ui.components.svg.diagram;

import org.junit.Test;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.SVGPoint;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class DiagramBuilderTest {

	private static String toHTML(DiagramBuilder builder) {
		return builder.toSVG(500, 300).toHTMLNode().toHTML();
	}

	private static List<String> getPaths(String html) {
		final List<String> result = new ArrayList<>();
		final Matcher matcher = Pattern.compile("<path[^>]*>").matcher(html);
		while(matcher.find()) {
			result.add(matcher.group());
		}
		return result;
	}

	private static void assertPoint(long x, long y, SVGPoint point) {
		assertEquals(x, point.x());
		assertEquals(y, point.y());
	}

	@Test
	public void attachPoints() {
		final DiagramRectangle rectangle = new DiagramBuilder().addRectangle(10, 20, 100, 40, "a");
		assertPoint(10, 20, rectangle.getPoint(AttachPoint.TOP_LEFT));
		assertPoint(60, 20, rectangle.getPoint(AttachPoint.TOP));
		assertPoint(110, 40, rectangle.getPoint(AttachPoint.RIGHT));
		assertPoint(110, 60, rectangle.getPoint(AttachPoint.BOTTOM_RIGHT));
		assertPoint(60, 40, rectangle.getPoint(AttachPoint.CENTER));

		final DiagramCircle circle = new DiagramBuilder().addCircle(100, 100, 50, "a");
		assertPoint(100, 100, circle.getPoint(AttachPoint.CENTER));
		assertPoint(50, 100, circle.getPoint(AttachPoint.LEFT));
		assertPoint(135, 65, circle.getPoint(AttachPoint.TOP_RIGHT));
	}

	@Test
	public void elementsAndLineStyle() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement a = builder.addRectangle(20, 20, 100, 40, "first").withFillColor(new Color(1, 2, 3));
		final DiagramElement b = builder.addCircle(300, 40, 30, "second");
		builder.connect(a.at(AttachPoint.RIGHT), b.at(AttachPoint.LEFT)).withColor(Color.RED).withWidth(3).withDash(6, 4);
		final String html = toHTML(builder);

		assertTrue(html, html.contains(">first<"));
		assertTrue(html, html.contains(">second<"));
		assertTrue(html, html.contains("fill:#010203"));
		final List<String> paths = getPaths(html);
		assertEquals(1, paths.size());
		assertTrue(paths.get(0), paths.get(0).contains("M120.00,40.00 L270.00,40.00"));
		assertTrue(paths.get(0), paths.get(0).contains("stroke:#ff0000;stroke-width:3;"));
		assertTrue(paths.get(0), paths.get(0).contains("stroke-dasharray:6 4;"));
		assertTrue("the elements are over the lines", html.indexOf("<path") < html.indexOf("<rect"));
	}

	@Test
	public void arrows() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement a = builder.addRectangle(20, 20, 100, 40, "a");
		final DiagramElement b = builder.addRectangle(270, 20, 100, 40, "b");
		builder.connect(a, b).withArrowAtStart().withArrowAtEnd();
		final List<String> paths = getPaths(toHTML(builder));
		assertEquals(3, paths.size());
		assertTrue(paths.get(0), paths.get(0).contains("M128.00,40.00 L262.00,40.00")); // stops at the base of the arrows
		assertTrue(paths.get(1), paths.get(1).contains("M270.00,40.00 L261.00,")); // the tips are on the borders
		assertTrue(paths.get(2), paths.get(2).contains("M120.00,40.00 L129.00,"));
	}

	@Test
	public void straightLines() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement a = builder.addRectangle(0, 0, 100, 100, "a");
		final DiagramElement b = builder.addCircle(250, 250, 50, "b");
		builder.connect(a, b).withStraightLine();
		builder.connect(a.at(AttachPoint.RIGHT), b.at(AttachPoint.TOP)).withStraightLine();
		// Towards the centers, but from border to border
		final List<String> paths = getPaths(toHTML(builder));
		assertTrue(paths.get(0), paths.get(0).contains("M100.00,100.00 L215.00,215.00"));
		assertTrue(paths.get(1), paths.get(1).contains("M100.00,50.00 L250.00,200.00"));
	}

	@Test
	public void straightLineWhenThereIsNoPath() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement a = builder.addRectangle(20, 20, 100, 40, "a");
		final DiagramElement b = builder.addRectangle(300, 120, 100, 40, "b");
		builder.addRectangle(110, 10, 30, 60, "over the start");
		builder.connect(a.at(AttachPoint.RIGHT), b.at(AttachPoint.LEFT));
		final List<String> paths = getPaths(toHTML(builder));
		assertTrue(paths.get(0), paths.get(0).contains("d=\"M120.00,40.00 L300.00,140.00\""));
	}

	@Test
	public void containers() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement container = builder.addRectangle(20, 20, 200, 150, "container");
		final DiagramElement inner = container.addRectangle(20, 40, 80, 40, "inner");
		final DiagramElement outside = builder.addRectangle(350, 60, 80, 40, "outside");
		builder.connect(inner.at(AttachPoint.RIGHT), outside.at(AttachPoint.LEFT));
		builder.connect(inner.at(AttachPoint.LEFT), container.at(AttachPoint.LEFT));
		final String html = toHTML(builder);
		// The lines cross the container, which is behind them
		final List<String> paths = getPaths(html);
		assertTrue(paths.get(0), paths.get(0).contains("M120.00,80.00 L350.00,80.00"));
		assertTrue(html.indexOf(">container<") < html.indexOf("<path"));
		assertTrue(html.indexOf(">inner<") > html.lastIndexOf("<path"));
		// The second one stays inside
		final Matcher x = Pattern.compile("[ML](\\d+)\\.").matcher(paths.get(1));
		while(x.find()) {
			assertTrue(paths.get(1), Integer.parseInt(x.group(1)) >= 20);
		}
	}

	@Test
	public void innerPositionsAreRelative() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement rectangle = builder.addRectangle(100, 50, 200, 150, "rectangle");
		assertPoint(110, 80, rectangle.addRectangle(10, 30, 50, 20, "a").getPoint(AttachPoint.TOP_LEFT));
		final DiagramElement nested = rectangle.addRectangle(80, 30, 100, 100, "nested");
		assertPoint(230, 130, nested.addCircle(50, 50, 20, "b").getPoint(AttachPoint.CENTER));
		// From the center of a circle
		final DiagramElement circle = builder.addCircle(400, 100, 50, "circle");
		assertPoint(390, 95, circle.addRectangle(-10, -5, 20, 10, "c").getPoint(AttachPoint.TOP_LEFT));
	}

	@Test
	public void nestedContainersAreCrossed() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement container = builder.addRectangle(20, 20, 250, 200, "container");
		final DiagramElement nested = container.addRectangle(20, 40, 150, 120, "nested");
		final DiagramElement inner = nested.addRectangle(20, 40, 80, 40, "inner");
		final DiagramElement outside = builder.addRectangle(350, 100, 80, 40, "outside");
		builder.connect(inner.at(AttachPoint.RIGHT), outside.at(AttachPoint.LEFT));
		final String html = toHTML(builder);
		assertTrue(getPaths(html).get(0), getPaths(html).get(0).contains("M140.00,120.00 L350.00,120.00"));
		assertTrue(html.indexOf(">container<") < html.indexOf(">nested<"));
		assertTrue(html.indexOf(">nested<") < html.indexOf("<path"));
	}

	@Test
	public void coordinatesAreNotEnoughToBeInside() {
		final DiagramBuilder builder = new DiagramBuilder();
		builder.addRectangle(20, 20, 200, 150, "around");
		builder.addRectangle(40, 60, 80, 40, "over");
		assertTrue(toHTML(builder).contains("y=\"95\"")); // The text stays in the middle
	}

	@Test
	public void longTextIsShortened() {
		final DiagramBuilder builder = new DiagramBuilder();
		builder.addRectangle(20, 20, 80, 40, "A text that is much too long");
		final String html = toHTML(builder);
		assertTrue(html, html.contains("\u2026"));
		assertTrue(html, html.contains("<title>A text that is much too long</title>"));
	}

	@Test
	public void manyElements() {
		final DiagramBuilder builder = new DiagramBuilder();
		final List<DiagramElement> elements = new ArrayList<>();
		for(int i = 0; i < 60; i++) {
			elements.add(builder.addRectangle(20 + (i % 10) * 120, 20 + (i / 10) * 90, 70, 40, "e" + i).withFillColor(new ColorHSL(6 * i, 50, 50)));
		}
		for(int i = 0; i < 80; i++) {
			builder.connect(elements.get(i % 60), elements.get((i * 7 + 13) % 60));
		}
		final long start_ms = System.currentTimeMillis();
		final String html = builder.toSVG(1250, 560).toHTMLNode().toHTML();
		final long duration_ms = System.currentTimeMillis() - start_ms;
		System.out.println("80 connectors between 60 elements: " + duration_ms + " ms");
		assertEquals(80, getPaths(html).size());
		assertFalse(html.contains("NaN"));
		assertTrue(duration_ms + " ms", duration_ms < 20_000);
	}

	@Test
	public void badParameters() {
		final DiagramBuilder builder = new DiagramBuilder();
		final DiagramElement a = builder.addRectangle(0, 0, 100, 100, "a");
		final DiagramElement b = builder.addCircle(200, 200, 10, "b");
		final DiagramElement other = new DiagramBuilder().addCircle(200, 200, 10, "other");
		assertThrows(UIConfigurationException.class, () -> builder.addRectangle(0, 0, 0, 10, ""));
		assertThrows(UIConfigurationException.class, () -> builder.addCircle(0, 0, -1, ""));
		assertThrows(UIConfigurationException.class, () -> builder.connect(a, other));
		assertThrows(UIConfigurationException.class, () -> a.addRectangle(50, 50, 51, 10, "too wide"));
		assertThrows(UIConfigurationException.class, () -> b.addCircle(5, 0, 6, "too far"));
		assertThrows(UIConfigurationException.class, () -> builder.connect(a, a));
		assertThrows(UIConfigurationException.class, () -> builder.connect(a, b).withWidth(0));
		assertThrows(UIConfigurationException.class, () -> builder.connect(a, b).withDash(0, 3));
		assertThrows(UIConfigurationException.class, () -> builder.withMargin(0));
	}
}
