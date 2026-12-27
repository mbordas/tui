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

import org.jetbrains.annotations.NotNull;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGGroup;
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays how quantities flow between nodes, from left to right. The nodes are created from the flows. The
 * height of nodes and flows is proportional to their value.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the diagram with any SVG component.
 */
public class SankeyDiagramBuilder {

	private static final int LIGHTER_NODES_percent = 45;
	private static final double FLOW_OPACITY = 0.4;
	private static final double HIGHLIGHTED_FLOW_OPACITY = 0.65;

	private static final int MARGIN_px = 10;
	private static final int NODE_WIDTH_px = 14;
	private static final double NODES_SPACE_px = 16.0;
	private static final double MIN_THICKNESS_px = 1.0;
	private static final int MIN_DIAGRAM_SIZE_px = 40;
	private static final int MIN_HOVERING_HEIGHT_px = 8;

	private static final float FONT_SIZE_em = 0.8f;
	private static final int LABEL_OFFSET_px = 6;
	private static final int LABEL_HEIGHT_px = 16;
	private static final int TOOLTIP_PADDING_px = 8;
	private static final int TOOLTIP_DISTANCE_px = 6;

	private static final int NB_LAYOUT_ITERATIONS = 32;

	private record FlowKey(String source, String target) {
	}

	/**
	 * When a flow goes over some columns, it goes through one hidden node in each of them. This way it has its own space, and doesn't cross
	 * the nodes of these columns.
	 */
	private static class Node {
		final String label; // null if hidden
		final int column;
		final List<Link> incoming = new ArrayList<>();
		final List<Link> outgoing = new ArrayList<>();
		double value = 0.0;
		double y_px = 0.0;
		double height_px = 0.0;

		Node(String label, int column) {
			this.label = label;
			this.column = column;
		}

		double center_px() {
			return y_px + height_px / 2;
		}
	}

	/** The part of a flow between two consecutive columns. */
	private static class Link {
		final Node from;
		final Node to;
		final double value;
		double fromY_px = 0.0;
		double toY_px = 0.0;

		Link(Node from, Node to, double value) {
			this.from = from;
			this.to = to;
			this.value = value;
			from.outgoing.add(this);
			to.incoming.add(this);
		}
	}

	private record Flow(FlowKey key, double value, List<Link> links) {
	}

	private record Layout(Map<String, Node> nodes, List<List<Node>> columns, List<Flow> flows) {
	}

	private record Geometry(double left_px, double columnsDistance_px, double pixelsByUnit) {
		double getX_px(Node node) {
			return left_px + node.column * columnsDistance_px;
		}
	}

	private final Map<FlowKey, Double> m_flows = new LinkedHashMap<>();
	private final List<BiConsumer<SVG, Map<String, SVGRectangle>>> m_drawings = new ArrayList<>();
	private Function<Double, String> m_valueFormatter = XYChartBuilder::formatNumber;
	private boolean m_hovering = true;
	private ColorHSL m_paletteStart = ChartStyle.DEFAULT_PALETTE_START;
	private ColorHSL m_paletteEnd = ChartStyle.DEFAULT_PALETTE_END;
	private Map<String, ColorHSL> m_colors = Map.of();

	/**
	 * Adds a flow between two nodes, given by their labels. If there is already one between them, their values are added. Flows must not make
	 * any loop.
	 *
	 * @param value Must be positive. A flow is not displayed when its value is zero.
	 */
	public SankeyDiagramBuilder addFlow(@NotNull String source, @NotNull String target, double value) {
		if(!Double.isFinite(value) || value < 0.0) {
			throw new UIConfigurationException("Bad value for a flow: '%s' to '%s' = %s", source, target, value);
		}
		if(source.equals(target)) {
			throw new UIConfigurationException("A flow can't go back to its source: '%s'", source);
		}
		m_flows.merge(new FlowKey(source, target), value, Double::sum);
		return this;
	}

	/**
	 * Sets how the values are written, for example to add a unit.
	 */
	public SankeyDiagramBuilder withValueFormatter(@NotNull Function<Double, String> formatter) {
		m_valueFormatter = formatter;
		return this;
	}

	/**
	 * The colors of the nodes are interpolated between the given ones, then one out of two is made lighter. A flow has the color of its
	 * source.
	 */
	public SankeyDiagramBuilder withPalette(@NotNull ColorHSL start, @NotNull ColorHSL end) {
		m_paletteStart = start;
		m_paletteEnd = end;
		return this;
	}

	/**
	 * Sets the color of each node, by label. Nodes without any color keep the one of the palette, and unknown labels are ignored.
	 */
	public SankeyDiagramBuilder withColors(@NotNull Map<String, ColorHSL> colors) {
		m_colors = Map.copyOf(colors);
		return this;
	}

	/**
	 * By default, nodes and flows are highlighted when the mouse is over them. Disable it when your own drawings have to react to the mouse
	 * (title or clickable zone).
	 */
	public SankeyDiagramBuilder withHovering(boolean enabled) {
		m_hovering = enabled;
		return this;
	}

	/**
	 * Completes the diagram with any SVG component. The drawer is called by {@link #toSVG(int, int)} with the resulting SVG and the
	 * rectangle of each node, by label. It is not called when there is nothing to display.
	 */
	public SankeyDiagramBuilder withDrawing(@NotNull BiConsumer<SVG, Map<String, SVGRectangle>> drawer) {
		m_drawings.add(drawer);
		return this;
	}

	public SVG toSVG(int width_px, int height_px) {
		final SVG result = new SVG(width_px, height_px);
		final Layout layout = createLayout();
		if(layout.flows.isEmpty()) {
			return result;
		}

		// The labels of the first and last columns are outside of the diagram
		final int lastColumn = layout.columns.size() - 1;
		final int maxLabelWidth_px = width_px / 5;
		final int leftLabelsWidth_px = Math.min(maxLabelWidth_px, computeLabelsWidth_px(layout.columns.get(0)));
		final int rightLabelsWidth_px = Math.min(maxLabelWidth_px, computeLabelsWidth_px(layout.columns.get(lastColumn)));
		final double left_px = MARGIN_px + leftLabelsWidth_px + LABEL_OFFSET_px;
		final double right_px = width_px - MARGIN_px - rightLabelsWidth_px - LABEL_OFFSET_px - NODE_WIDTH_px;
		final double diagramHeight_px = height_px - 2 * MARGIN_px;
		final double columnsDistance_px = (right_px - left_px) / lastColumn;
		if(columnsDistance_px < 2 * NODE_WIDTH_px || diagramHeight_px < MIN_DIAGRAM_SIZE_px) {
			throw new UIConfigurationException("%dx%d pixels is too small for this diagram", width_px, height_px);
		}

		final Geometry geometry = new Geometry(left_px, columnsDistance_px, computePositions(layout, diagramHeight_px));
		final Map<String, ColorHSL> colors = computeColors(layout.nodes.keySet());
		for(Flow flow : layout.flows) {
			result.add(drawFlow(flow, geometry, colors, FLOW_OPACITY));
		}
		final Map<String, SVGRectangle> rectangles = new LinkedHashMap<>();
		layout.nodes.forEach((label, node) -> {
			final SVGRectangle rectangle = createRectangle(node, geometry);
			rectangle.withStrokeColor(null).withFillColor(colors.get(label));
			rectangles.put(label, result.add(rectangle));
		});
		final Map<String, SVGGroup> labels = new LinkedHashMap<>();
		layout.nodes.forEach((label, node) -> labels.put(label, result.add(createLabel(node, geometry, lastColumn, maxLabelWidth_px))));

		if(m_hovering) {
			addHovering(result, layout, geometry, colors, labels, width_px);
		}
		m_drawings.forEach(drawer -> drawer.accept(result, rectangles));
		return result;
	}

	private Map<String, ColorHSL> computeColors(Collection<String> labels) {
		final List<ColorHSL> palette = ChartStyle.computeColors(m_paletteStart, m_paletteEnd, labels.size(), LIGHTER_NODES_percent);
		final Map<String, ColorHSL> result = new LinkedHashMap<>();
		for(String label : labels) {
			result.put(label, m_colors.getOrDefault(label, palette.get(result.size())));
		}
		return result;
	}

	// LAYOUT

	private Layout createLayout() {
		final Map<FlowKey, Double> displayedFlows = new LinkedHashMap<>(m_flows);
		displayedFlows.values().removeIf(value -> value == 0.0);

		final Map<String, Node> nodes = new LinkedHashMap<>();
		final List<List<Node>> columns = new ArrayList<>();
		computeColumns(displayedFlows.keySet()).forEach((label, column) -> nodes.put(label, createNode(label, column, columns)));

		final List<Flow> flows = new ArrayList<>();
		displayedFlows.forEach((key, value) -> {
			final Node target = nodes.get(key.target);
			final List<Link> links = new ArrayList<>();
			Node from = nodes.get(key.source);
			while(from.column + 1 < target.column) {
				final Node hidden = createNode(null, from.column + 1, columns);
				links.add(new Link(from, hidden, value));
				from = hidden;
			}
			links.add(new Link(from, target, value));
			flows.add(new Flow(key, value, links));
		});

		columns.forEach(column -> column.forEach(node -> node.value = Math.max(sum(node.incoming), sum(node.outgoing))));
		return new Layout(nodes, columns, flows);
	}

	private static Node createNode(String label, int column, List<List<Node>> columns) {
		while(columns.size() <= column) {
			columns.add(new ArrayList<>());
		}
		final Node result = new Node(label, column);
		columns.get(column).add(result);
		return result;
	}

	private static double sum(List<Link> links) {
		return links.stream().mapToDouble(link -> link.value).sum();
	}

	/**
	 * Each node is put on the right of all its sources. The nodes are in the order of the flows.
	 */
	private static Map<String, Integer> computeColumns(Collection<FlowKey> flows) {
		final Map<String, Integer> result = new LinkedHashMap<>();
		final Map<String, Integer> nbRemainingSources = new LinkedHashMap<>();
		final Map<String, List<String>> targets = new LinkedHashMap<>();
		for(FlowKey flow : flows) {
			result.put(flow.source, 0);
			result.put(flow.target, 0);
			nbRemainingSources.merge(flow.target, 1, Integer::sum);
			targets.computeIfAbsent(flow.source, source -> new ArrayList<>()).add(flow.target);
		}

		final Deque<String> ready = new ArrayDeque<>(result.keySet().stream().filter(label -> !nbRemainingSources.containsKey(label)).toList());
		while(!ready.isEmpty()) {
			final String source = ready.poll();
			for(String target : targets.getOrDefault(source, List.of())) {
				result.merge(target, result.get(source) + 1, Math::max);
				if(nbRemainingSources.merge(target, -1, Integer::sum) == 0) {
					nbRemainingSources.remove(target);
					ready.add(target);
				}
			}
		}
		if(!nbRemainingSources.isEmpty()) {
			throw new UIConfigurationException("Flows make a loop, look at: %s", nbRemainingSources.keySet());
		}
		return result;
	}

	/**
	 * Moves each node close to the ones it is connected to, in order to have few crossings between flows.
	 *
	 * @return The number of pixels for one unit of value.
	 */
	private static double computePositions(Layout layout, double height_px) {
		final int maxNbNodes = layout.columns.stream().mapToInt(List::size).max().orElse(1);
		final double space_px = Math.min(NODES_SPACE_px, height_px / 2 / maxNbNodes);
		final double pixelsByUnit = layout.columns.stream()
				.mapToDouble(column -> (height_px - (column.size() - 1) * space_px) / column.stream().mapToDouble(node -> node.value).sum())
				.min().orElse(1.0);

		for(List<Node> column : layout.columns) {
			column.forEach(node -> node.height_px = node.value * pixelsByUnit);
			double y_px = MARGIN_px + (height_px - (column.size() - 1) * space_px - column.stream().mapToDouble(node -> node.height_px).sum()) / 2;
			for(Node node : column) {
				node.y_px = y_px;
				y_px += node.height_px + space_px;
			}
		}

		for(int i = 0; i < NB_LAYOUT_ITERATIONS; i++) {
			for(int column = layout.columns.size() - 2; column >= 0; column--) {
				moveNodes(layout.columns.get(column), false, space_px, height_px);
			}
			for(int column = 1; column < layout.columns.size(); column++) {
				moveNodes(layout.columns.get(column), true, space_px, height_px);
			}
		}

		for(List<Node> column : layout.columns) {
			for(Node node : column) {
				node.incoming.sort(Comparator.comparingDouble(link -> link.from.center_px()));
				node.outgoing.sort(Comparator.comparingDouble(link -> link.to.center_px()));
				double y_px = node.y_px;
				for(Link link : node.incoming) {
					link.toY_px = y_px;
					y_px += link.value * pixelsByUnit;
				}
				y_px = node.y_px;
				for(Link link : node.outgoing) {
					link.fromY_px = y_px;
					y_px += link.value * pixelsByUnit;
				}
			}
		}
		return pixelsByUnit;
	}

	private static void moveNodes(List<Node> column, boolean towardsSources, double space_px, double height_px) {
		for(Node node : column) {
			final List<Link> links = towardsSources ? node.incoming : node.outgoing;
			if(!links.isEmpty()) {
				final double center_px = links.stream()
						.mapToDouble(link -> link.value * (towardsSources ? link.from : link.to).center_px()).sum() / sum(links);
				node.y_px = center_px - node.height_px / 2;
			}
		}

		// Removing overlaps, first downwards then upwards
		column.sort(Comparator.comparingDouble(Node::center_px));
		double top_px = MARGIN_px;
		for(Node node : column) {
			node.y_px = Math.max(node.y_px, top_px);
			top_px = node.y_px + node.height_px + space_px;
		}
		double bottom_px = MARGIN_px + height_px;
		for(int i = column.size() - 1; i >= 0; i--) {
			final Node node = column.get(i);
			node.y_px = Math.min(node.y_px, bottom_px - node.height_px);
			bottom_px = node.y_px - space_px;
		}
	}

	// DRAWING

	private static SVGRectangle createRectangle(Node node, Geometry geometry) {
		return new SVGRectangle(Math.round(geometry.getX_px(node)), Math.round(node.y_px), NODE_WIDTH_px,
				Math.max(1, Math.round(node.height_px))).withCornerRadius(2, 2);
	}

	private static SVGComponent drawFlow(Flow flow, Geometry geometry, Map<String, ColorHSL> colors, double opacity) {
		return createFlowPath(flow, geometry)
				.withStrokeColor(null)
				.withFillColor(colors.get(flow.key.source))
				.withFillOpacity(opacity);
	}

	private static SVGPath createFlowPath(Flow flow, Geometry geometry) {
		final double thickness_px = Math.max(MIN_THICKNESS_px, flow.value * geometry.pixelsByUnit);
		final Link first = flow.links.get(0);
		final SVGPath result = new SVGPath(geometry.getX_px(first.from) + NODE_WIDTH_px, first.fromY_px);

		// Top side, to the right
		for(Link link : flow.links) {
			final double start_px = geometry.getX_px(link.from) + NODE_WIDTH_px;
			final double end_px = geometry.getX_px(link.to);
			final double middle_px = (start_px + end_px) / 2;
			if(link != first) { // Going through a hidden node
				result.lineAbsolute(start_px, link.fromY_px);
			}
			result.curveAbsolute(middle_px, link.fromY_px, middle_px, link.toY_px, end_px, link.toY_px);
		}

		// Bottom side, to the left
		for(int i = flow.links.size() - 1; i >= 0; i--) {
			final Link link = flow.links.get(i);
			final double start_px = geometry.getX_px(link.from) + NODE_WIDTH_px;
			final double end_px = geometry.getX_px(link.to);
			final double middle_px = (start_px + end_px) / 2;
			result.lineAbsolute(end_px, link.toY_px + thickness_px);
			result.curveAbsolute(middle_px, link.toY_px + thickness_px, middle_px, link.fromY_px + thickness_px,
					start_px, link.fromY_px + thickness_px);
		}
		return result.close();
	}

	private int computeLabelsWidth_px(List<Node> column) {
		return column.stream().filter(node -> node.label != null)
				.mapToInt(node -> Math.max(ChartStyle.estimateWidth_px(node.label, FONT_SIZE_em),
						ChartStyle.estimateWidth_px(m_valueFormatter.apply(node.value), FONT_SIZE_em)))
				.max().orElse(0);
	}

	/** The value is under the label, when there is enough space. */
	private SVGGroup createLabel(Node node, Geometry geometry, int lastColumn, int maxOutsideWidth_px) {
		final boolean isFirst = node.column == 0;
		final boolean isOutside = isFirst || node.column == lastColumn;
		final int maxWidth_px = isOutside ? maxOutsideWidth_px
				: (int) geometry.columnsDistance_px - NODE_WIDTH_px - 2 * LABEL_OFFSET_px;
		final SVGText.Anchor anchor = isFirst ? SVGText.Anchor.END : SVGText.Anchor.START;
		final long x_px = Math.round(geometry.getX_px(node)) + (isFirst ? -LABEL_OFFSET_px : NODE_WIDTH_px + LABEL_OFFSET_px);
		final boolean withValue = node.height_px >= 2 * LABEL_HEIGHT_px;
		final long y_px = Math.round(node.center_px()) - (withValue ? LABEL_HEIGHT_px / 2 : 0);
		final SVGGroup result = new SVGGroup();
		result.add(ChartStyle.createText(x_px, y_px, ChartStyle.shorten(node.label, maxWidth_px, FONT_SIZE_em), anchor, FONT_SIZE_em,
				ChartStyle.TEXT_COLOR));
		if(withValue) {
			result.add(ChartStyle.createText(x_px, y_px + LABEL_HEIGHT_px, m_valueFormatter.apply(node.value), anchor, FONT_SIZE_em,
					ChartStyle.SECONDARY_TEXT_COLOR));
		}
		return result;
	}

	private void addHovering(SVG svg, Layout layout, Geometry geometry, Map<String, ColorHSL> colors,
			Map<String, SVGGroup> labels, int width_px) {
		for(Flow flow : layout.flows) {
			final Link link = flow.links.get(flow.links.size() / 2);
			final double middleX_px = (geometry.getX_px(link.from) + NODE_WIDTH_px + geometry.getX_px(link.to)) / 2;
			final double topY_px = (link.fromY_px + link.toY_px) / 2;

			final SVGGroup highlight = new SVGGroup();
			highlight.add(drawFlow(flow, geometry, colors, HIGHLIGHTED_FLOW_OPACITY));
			highlight.add(labels.get(flow.key.source)); // Otherwise it would be hidden by the highlighted flow
			addTooltip(highlight, middleX_px, topY_px, flow.key.source + " \u2192 " + flow.key.target, flow.value, width_px);
			svg.addHoveringZone(createFlowPath(flow, geometry).setTransparent(), highlight);
		}

		for(Node node : layout.nodes.values()) {
			final SVGGroup highlight = new SVGGroup();
			final List<Flow> flows = layout.flows.stream()
					.filter(flow -> node.label.equals(flow.key.source) || node.label.equals(flow.key.target)).toList();
			flows.forEach(flow -> highlight.add(drawFlow(flow, geometry, colors, HIGHLIGHTED_FLOW_OPACITY)));
			flows.stream().map(flow -> flow.key.source).distinct().forEach(source -> highlight.add(labels.get(source)));
			addTooltip(highlight, geometry.getX_px(node) + NODE_WIDTH_px / 2.0, node.y_px, node.label, node.value, width_px);

			final long height_px = Math.max(MIN_HOVERING_HEIGHT_px, Math.round(node.height_px));
			final SVGRectangle area = new SVGRectangle(Math.round(geometry.getX_px(node)), Math.round(node.center_px() - height_px / 2.0),
					NODE_WIDTH_px, height_px);
			svg.addHoveringZone(area.setTransparent(), highlight);
		}
	}

	/**
	 * Draws the tooltip above the given point, or below if there is not enough space.
	 */
	private void addTooltip(SVGGroup group, double centerX_px, double y_px, String title, double value, int width_px) {
		final String text = m_valueFormatter.apply(value);
		final int boxWidth_px = 2 * TOOLTIP_PADDING_px
				+ Math.max(ChartStyle.estimateWidth_px(title, FONT_SIZE_em), ChartStyle.estimateWidth_px(text, FONT_SIZE_em));
		final int boxHeight_px = 2 * LABEL_HEIGHT_px + TOOLTIP_PADDING_px;
		final long boxX_px = Math.max(0, Math.min(width_px - boxWidth_px, Math.round(centerX_px - boxWidth_px / 2.0)));
		final long aboveY_px = Math.round(y_px) - TOOLTIP_DISTANCE_px - boxHeight_px;
		final long boxY_px = aboveY_px >= 0 ? aboveY_px : Math.round(y_px) + TOOLTIP_DISTANCE_px;

		group.add(new SVGRectangle(boxX_px, boxY_px, boxWidth_px, boxHeight_px).withCornerRadius(4, 4))
				.withFillColor(Color.WHITE).withFillOpacity(0.95)
				.withStrokeColor(ChartStyle.GRID_COLOR);
		final long firstRowY_px = boxY_px + TOOLTIP_PADDING_px / 2 + LABEL_HEIGHT_px / 2;
		group.add(ChartStyle.createText(boxX_px + TOOLTIP_PADDING_px, firstRowY_px, title, SVGText.Anchor.START, FONT_SIZE_em,
				ChartStyle.SECONDARY_TEXT_COLOR));
		group.add(ChartStyle.createText(boxX_px + TOOLTIP_PADDING_px, firstRowY_px + LABEL_HEIGHT_px, text, SVGText.Anchor.START,
				FONT_SIZE_em, ChartStyle.TEXT_COLOR));
	}
}
