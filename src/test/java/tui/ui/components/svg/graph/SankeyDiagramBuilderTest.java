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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class SankeyDiagramBuilderTest {

	private static final int HEIGHT_px = 300;

	private static String toHTML(SankeyDiagramBuilder builder) {
		return builder.toSVG(700, HEIGHT_px).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	private static Map<String, SVGRectangle> getNodes(SankeyDiagramBuilder builder) {
		final Map<String, SVGRectangle> result = new HashMap<>();
		builder.withDrawing((svg, nodes) -> result.putAll(nodes)).toSVG(700, HEIGHT_px);
		return result;
	}

	private static long x(Map<String, SVGRectangle> nodes, String label) {
		return nodes.get(label).getTopLeftCorner().x();
	}

	private static long y(Map<String, SVGRectangle> nodes, String label) {
		return nodes.get(label).getTopLeftCorner().y();
	}

	@Test
	public void columnsAndHeights() {
		final Map<String, SVGRectangle> nodes = getNodes(new SankeyDiagramBuilder()
				.addFlow("a", "b", 30.0)
				.addFlow("b", "c", 20.0)
				.addFlow("b", "d", 10.0)
				.addFlow("a", "d", 30.0)); // goes over the column of b

		assertEquals(4, nodes.size());
		assertTrue(x(nodes, "a") < x(nodes, "b"));
		assertTrue(x(nodes, "b") < x(nodes, "c"));
		assertEquals(x(nodes, "c"), x(nodes, "d"));
		assertEquals(2.0, (double) nodes.get("a").getHeight() / nodes.get("b").getHeight(), 0.05);
		assertEquals(2.0, (double) nodes.get("d").getHeight() / nodes.get("c").getHeight(), 0.05);
	}

	@Test
	public void nodesDoNotOverlapAndStayInside() {
		final SankeyDiagramBuilder builder = new SankeyDiagramBuilder();
		for(int i = 0; i < 12; i++) {
			builder.addFlow("s" + i, "m" + i % 5, 1.0 + i).addFlow("m" + i % 5, "t" + (11 - i), 2.0 + i % 3).addFlow("s" + i, "t" + i, 1.0);
		}
		final List<SVGRectangle> nodes = List.copyOf(getNodes(builder).values());
		for(SVGRectangle node : nodes) {
			final long top_px = node.getTopLeftCorner().y();
			assertTrue(top_px >= 0 && top_px + node.getHeight() <= HEIGHT_px);
			for(SVGRectangle other : nodes) {
				if(other != node && other.getTopLeftCorner().x() == node.getTopLeftCorner().x() && other.getTopLeftCorner().y() >= top_px) {
					assertTrue(top_px + node.getHeight() <= other.getTopLeftCorner().y());
				}
			}
		}
	}

	@Test
	public void nodesAreSortedToAvoidCrossings() {
		final Map<String, SVGRectangle> nodes = getNodes(new SankeyDiagramBuilder()
				.addFlow("a", "c", 10.0)
				.addFlow("a", "d", 10.0)
				.addFlow("b", "e", 10.0)
				.addFlow("b", "c", 10.0));
		// c is fed by both, it must be between d and e
		final boolean between = y(nodes, "d") < y(nodes, "c") && y(nodes, "c") < y(nodes, "e");
		final boolean reversed = y(nodes, "e") < y(nodes, "c") && y(nodes, "c") < y(nodes, "d");
		assertTrue(between || reversed);
	}

	@Test
	public void sameFlowsAreAddedAndZeroIsIgnored() {
		final String html = toHTML(new SankeyDiagramBuilder().addFlow("a", "b", 1.0).addFlow("a", "b", 2.0).addFlow("a", "z", 0.0)
				.withValueFormatter(value -> value + " kg").withHovering(false));
		assertEquals(1, count(html, "<path"));
		assertEquals(2, count(html, ">3.0 kg<")); // both nodes
		assertFalse(html, html.contains(">z<"));
	}

	@Test
	public void hovering() {
		final SankeyDiagramBuilder builder = new SankeyDiagramBuilder().addFlow("a", "b", 1.0).addFlow("a", "c", 2.0);
		final String html = toHTML(builder);
		assertEquals(5, count(html, "class=\"tui-svg-hovering\"")); // 2 flows and 3 nodes
		assertTrue(html, html.contains(">a \u2192 b<"));
		assertEquals(0, count(toHTML(builder.withHovering(false)), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void colorsByLabel() {
		final ColorHSL green = new ColorHSL(120, 50, 40);
		final String html = toHTML(new SankeyDiagramBuilder().addFlow("a", "b", 1.0).withColors(Map.of("a", green)).withHovering(false));
		assertEquals(2, count(html, TUIColors.toCSSHex(green))); // the node and its flow
	}

	@Test
	public void noData() {
		assertFalse(toHTML(new SankeyDiagramBuilder()).contains("NaN"));
		assertFalse(toHTML(new SankeyDiagramBuilder().addFlow("a", "b", 0.0)).contains("NaN"));
	}

	@Test
	public void badParameters() {
		assertThrows(UIConfigurationException.class, () -> new SankeyDiagramBuilder().addFlow("a", "b", -1.0));
		assertThrows(UIConfigurationException.class, () -> new SankeyDiagramBuilder().addFlow("a", "b", Double.NaN));
		assertThrows(UIConfigurationException.class, () -> new SankeyDiagramBuilder().addFlow("a", "a", 1.0));
		assertThrows(UIConfigurationException.class,
				() -> toHTML(new SankeyDiagramBuilder().addFlow("a", "b", 1.0).addFlow("b", "c", 1.0).addFlow("c", "a", 1.0)));
		assertThrows(UIConfigurationException.class, () -> new SankeyDiagramBuilder().addFlow("a", "b", 1.0).toSVG(60, 300));
	}
}
