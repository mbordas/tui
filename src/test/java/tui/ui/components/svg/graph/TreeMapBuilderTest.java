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
import tui.ui.components.svg.SVGRectangle;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class TreeMapBuilderTest {

	private static final int WIDTH_px = 600;
	private static final int HEIGHT_px = 300;

	private static String toHTML(TreeMapBuilder builder) {
		return builder.toSVG(WIDTH_px, HEIGHT_px).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	private static TreeMapBuilder.Tiles getTiles(TreeMapBuilder builder) {
		final List<TreeMapBuilder.Tiles> result = new ArrayList<>();
		builder.withDrawing((svg, tiles) -> result.add(tiles)).toSVG(WIDTH_px, HEIGHT_px);
		return result.get(0);
	}

	private static double getArea(SVGRectangle rectangle) {
		// With the margin of 1 px on each side
		return (rectangle.getWidth() + 2.0) * (rectangle.getHeight() + 2.0);
	}

	private static boolean overlap(SVGRectangle a, SVGRectangle b) {
		return a.getTopLeftCorner().x() < b.getTopLeftCorner().x() + b.getWidth()
				&& b.getTopLeftCorner().x() < a.getTopLeftCorner().x() + a.getWidth()
				&& a.getTopLeftCorner().y() < b.getTopLeftCorner().y() + b.getHeight()
				&& b.getTopLeftCorner().y() < a.getTopLeftCorner().y() + a.getHeight();
	}

	@Test
	public void areasAreProportionalAndFillTheMap() {
		final Map<String, Double> values = Map.of("a", 60.0, "b", 60.0, "c", 40.0, "d", 30.0, "e", 20.0, "f", 20.0, "g", 10.0);
		final TreeMapBuilder.Tiles tiles = getTiles(new TreeMapBuilder().addValues(values));

		values.forEach((label, value) -> {
			final double expectedArea = WIDTH_px * HEIGHT_px * value / 240.0;
			assertEquals(label, expectedArea, getArea(tiles.get(label)), 0.03 * expectedArea);
		});
		final double sum = values.keySet().stream().mapToDouble(label -> getArea(tiles.get(label))).sum();
		assertEquals(WIDTH_px * HEIGHT_px, sum, 1e-9);
		// The largest one (first by label) is at the top left
		assertEquals(1, tiles.get("a").getTopLeftCorner().x());
		assertEquals(1, tiles.get("a").getTopLeftCorner().y());
	}

	@Test
	public void tilesDoNotOverlap() {
		final Map<String, Double> values = new LinkedHashMap<>();
		for(int i = 1; i <= 40; i++) {
			values.put("v" + i, (double) i * i);
		}
		final TreeMapBuilder.Tiles tiles = getTiles(new TreeMapBuilder().addValues(values));
		final List<SVGRectangle> rectangles = values.keySet().stream().map(tiles::get).toList();
		for(int i = 0; i < rectangles.size(); i++) {
			for(int j = 0; j < i; j++) {
				if(getArea(rectangles.get(i)) > 50 && getArea(rectangles.get(j)) > 50) {
					assertFalse(i + " / " + j, overlap(rectangles.get(i), rectangles.get(j)));
				}
			}
		}
	}

	@Test
	public void groups() {
		final TreeMapBuilder builder = new TreeMapBuilder()
				.addGroup("g1", Map.of("other", 30.0, "a", 50.0))
				.addGroup("g2", Map.of("other", 20.0, "zero", 0.0))
				.addValues(Map.of("alone", 20.0));
		final TreeMapBuilder.Tiles tiles = getTiles(builder);

		assertNotNull(tiles.get("alone"));
		assertNull(tiles.get("g2", "zero"));
		assertNull(tiles.get("unknown", "zero"));
		for(String label : List.of("other", "a")) {
			final SVGRectangle tile = tiles.get("g1", label);
			final SVGRectangle group = tiles.get("g1");
			assertTrue(tile.getTopLeftCorner().x() >= group.getTopLeftCorner().x());
			assertTrue(tile.getTopLeftCorner().y() > group.getTopLeftCorner().y()); // under the title
			assertTrue(tile.getTopLeftCorner().x() + tile.getWidth() <= group.getTopLeftCorner().x() + group.getWidth());
			assertTrue(tile.getTopLeftCorner().y() + tile.getHeight() <= group.getTopLeftCorner().y() + group.getHeight());
		}
		assertFalse(overlap(tiles.get("g1"), tiles.get("g2")));

		final String html = toHTML(builder);
		assertTrue(html, html.contains(">g1 \u203a a<"));
		assertTrue(html, html.contains(">80 (66.7%)<")); // the whole group
	}

	@Test
	public void labelsAreDisplayedOnlyWhenThereIsEnoughSpace() {
		final String html = toHTML(new TreeMapBuilder().addValues(Map.of("big", 10_000.0, "tiny", 1.0)).withHovering(false));
		assertTrue(html, html.contains(">big<"));
		assertTrue(html, html.contains(">10000<"));
		assertFalse(html, html.contains(">tiny<"));
	}

	@Test
	public void hovering() {
		final TreeMapBuilder builder = new TreeMapBuilder().addGroup("g", Map.of("a", 1.0, "b", 3.0));
		assertEquals(3, count(toHTML(builder), "class=\"tui-svg-hovering\"")); // the title and 2 tiles
		assertTrue(toHTML(builder).contains(">3 (75.0%)<"));
		assertEquals(0, count(toHTML(builder.withHovering(false)), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void colorsByLabel() {
		final String green = TUIColors.toCSSHex(new ColorHSL(120, 50, 40));
		final TreeMapBuilder builder = new TreeMapBuilder().addGroup("g", Map.of("a", 1.0, "b", 3.0)).withHovering(false);
		assertEquals(2, count(toHTML(builder.withColors(Map.of("g", new ColorHSL(120, 50, 40)))), green));
		assertEquals(1, count(toHTML(builder.withColors(Map.of("a", new ColorHSL(120, 50, 40)))), green));
	}

	@Test
	public void noData() {
		assertFalse(toHTML(new TreeMapBuilder()).contains("NaN"));
		assertFalse(toHTML(new TreeMapBuilder().addValues(Map.of("a", 0.0)).addGroup("g", Map.of())).contains("NaN"));
	}

	@Test
	public void badParameters() {
		assertThrows(UIConfigurationException.class, () -> new TreeMapBuilder().addValues(Map.of("a", -1.0)));
		assertThrows(UIConfigurationException.class, () -> new TreeMapBuilder().addGroup("g", Map.of("a", Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> new TreeMapBuilder().addValues(Map.of("g", 1.0)).addGroup("g", Map.of()));
		assertThrows(UIConfigurationException.class, () -> new TreeMapBuilder().toSVG(600, 10));
	}
}
