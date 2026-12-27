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

package tui.ui.components.svg.graph;

import org.junit.Test;
import tui.ui.UIConfigurationException;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class PieChartBuilderTest {

	private static String toHTML(Map<String, Double> values) {
		return new PieChartBuilder(values).toSVG(500, 200).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(java.util.regex.Pattern.quote(searched), -1).length - 1;
	}

	@Test
	public void slicesAreSortedAndDrawnClockwiseFromTheTop() {
		final String html = toHTML(Map.of("small", 1.0, "big", 3.0));

		// The pie is centered on (100,100) with a radius of 90. The biggest slice ends on the left.
		assertTrue(html, html.contains("d=\"M100.00,100.00 L100.00,10.00 A90.00,90.00,0,1,1,10.00,100.00 Z\""));
		assertTrue(html, html.contains("d=\"M100.00,100.00 L10.00,100.00 A90.00,90.00,0,0,1,100.00,10.00 Z\""));
		assertTrue(html.indexOf(">big<") < html.indexOf(">small<"));
		assertTrue(html.contains(">75.0%<"));
		assertTrue(html.contains(">25.0%<"));
		assertTrue(html.contains("big: 3 (75.0%)"));
	}

	@Test
	public void singleSliceIsAFullDisc() {
		final String html = toHTML(Map.of("all", 5.0, "none", 0.0));

		assertFalse(html, html.contains("<path"));
		assertEquals(3, count(html, "<circle")); // the slice, its hovering area and its highlight
		assertTrue(html.contains(">0.0%<"));
	}

	@Test
	public void noData() {
		assertEquals(1, count(toHTML(Map.of()), "<circle"));
		assertEquals(1, count(toHTML(Map.of("a", 0.0, "b", 0.0)), "<circle"));
	}

	@Test
	public void longLabelIsShortened() {
		final String label = "A very long label that can't be displayed entirely in the legend";
		final String html = toHTML(Map.of(label, 1.0));

		assertFalse(html, html.contains(">" + label + "<"));
		assertTrue(html, html.contains("\u2026<"));
		assertTrue(html, html.contains(label + ": 1 (100.0%)"));
	}

	@Test
	public void valueFormatter() {
		final String html = new PieChartBuilder(Map.of("a", 1234.5)).withValueFormatter(value -> value + " EUR")
				.toSVG(500, 200).toHTMLNode().toHTML();
		assertTrue(html, html.contains(">1234.5 EUR<"));
		assertTrue(toHTML(Map.of("a", 1234.5)).contains(">1,234.5<"));
	}

	@Test
	public void colors() {
		final ColorHSL start = new ColorHSL(100, 50, 40);
		final ColorHSL end = new ColorHSL(200, 50, 40);
		final PieChartBuilder builder = new PieChartBuilder(Map.of()).withPalette(start, end);

		assertEquals(List.of(start), builder.computeColors(1));
		assertEquals(List.of(start, TUIColors.palette(start, end, 3).get(1).lighter(45), end), builder.computeColors(3));
	}

	@Test
	public void colorsByLabel() {
		final ColorHSL green = new ColorHSL(120, 50, 40);
		final PieChartBuilder builder = new PieChartBuilder(Map.of("a", 3.0, "b", 1.0));
		final String defaultColorOfA = "fill:" + TUIColors.toCSSHex(builder.computeColors(2).get(0));
		final String defaultColorOfB = "fill:" + TUIColors.toCSSHex(builder.computeColors(2).get(1));

		final String html = builder.withColors(Map.of("b", green, "unknown", new ColorHSL(0, 50, 40)))
				.toSVG(500, 200).toHTMLNode().toHTML();

		assertEquals(4, count(html, "fill:" + TUIColors.toCSSHex(green))); // slice, legend, hovering area and highlight
		assertEquals(4, count(html, defaultColorOfA));
		assertFalse(html, html.contains(defaultColorOfB));
	}

	@Test
	public void badParameters() {
		final Map<String, Double> nullValue = new HashMap<>();
		nullValue.put("a", null);
		assertThrows(UIConfigurationException.class, () -> new PieChartBuilder(nullValue));
		assertThrows(UIConfigurationException.class, () -> new PieChartBuilder(Map.of("a", -1.0)));
		assertThrows(UIConfigurationException.class, () -> new PieChartBuilder(Map.of("a", Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> new PieChartBuilder(Map.of()).toSVG(400, 20));
	}
}
