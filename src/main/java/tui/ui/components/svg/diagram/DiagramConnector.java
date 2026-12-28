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

import org.jetbrains.annotations.NotNull;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.SVGPoint;
import tui.ui.components.svg.diagram.ConnectorRouter.Box;
import tui.ui.components.svg.diagram.ConnectorRouter.Direction;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;
import tui.ui.components.svg.diagram.ConnectorRouter.Terminal;
import tui.ui.components.svg.diagram.DiagramElement.Attachment;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A line between two elements of a diagram. It is created by the {@link DiagramBuilder}.
 */
public class DiagramConnector {

	private static final double CORNER_RADIUS_px = 6.0;
	private static final int ARROW_MIN_LENGTH_px = 7;
	private static final int ARROW_LENGTH_BY_WIDTH = 2;
	private static final double ARROW_HALF_WIDTH_RATIO = 0.45;

	private final Attachment m_start;
	private final Attachment m_end;
	private Color m_color = new Color(80, 80, 80);
	private int m_width_px = 1;
	private int m_dashLength_px = 0;
	private int m_dashSpace_px = 0;
	private boolean m_arrowAtStart = false;
	private boolean m_arrowAtEnd = false;
	private boolean m_straight = false;

	DiagramConnector(Attachment start, Attachment end) {
		m_start = start;
		m_end = end;
	}

	public DiagramConnector withColor(@NotNull Color color) {
		m_color = color;
		return this;
	}

	public DiagramConnector withColor(@NotNull ColorHSL color) {
		return withColor(color.toRGB());
	}

	public DiagramConnector withWidth(int width_px) {
		if(width_px < 1) {
			throw new UIConfigurationException("Bad width for a connector: %d", width_px);
		}
		m_width_px = width_px;
		return this;
	}

	/**
	 * Draws a dashed line. By default, it is continuous.
	 */
	public DiagramConnector withDash(int length_px, int space_px) {
		if(length_px < 1 || space_px < 1) {
			throw new UIConfigurationException("Bad dash for a connector: %d %d", length_px, space_px);
		}
		m_dashLength_px = length_px;
		m_dashSpace_px = space_px;
		return this;
	}

	public DiagramConnector withArrowAtStart() {
		m_arrowAtStart = true;
		return this;
	}

	public DiagramConnector withArrowAtEnd() {
		m_arrowAtEnd = true;
		return this;
	}

	/**
	 * Goes straight from the start to the end, without avoiding the other elements.
	 */
	public DiagramConnector withStraightLine() {
		m_straight = true;
		return this;
	}

	// PATH

	/**
	 * Avoids the elements if it is possible, otherwise gives a straight line.
	 */
	List<Point> computePath(ConnectorRouter router, Collection<DiagramElement> elements) {
		if(!m_straight) {
			// The containers of both ends have to be crossed
			final List<Box> obstacles = elements.stream()
					.filter(element -> !element.isAround(m_start.element()) && !element.isAround(m_end.element()))
					.map(DiagramElement::getBounds).toList();
			final List<Point> result = router.route(createTerminals(m_start, m_end.element()), createTerminals(m_end, m_start.element()),
					obstacles);
			if(result != null) {
				return result;
			}
		}
		return List.of(getStraightEnd(m_start, m_end), getStraightEnd(m_end, m_start));
	}

	private static Point getStraightEnd(Attachment attachment, Attachment other) {
		final DiagramElement element = attachment.element();
		return Point.of(attachment.point() == AttachPoint.CENTER ? element.getBorderPoint(other.element().getPoint(other.point()))
				: element.getPoint(attachment.point()));
	}

	/**
	 * A corner can be left in two directions. From the center, the line can cross any side.
	 */
	private static List<Terminal> createTerminals(Attachment attachment, DiagramElement other) {
		final Box bounds = attachment.element().getBounds();
		final boolean inward = attachment.element().isAround(other);
		final List<Terminal> result = new ArrayList<>();
		for(Direction direction : Direction.values()) {
			final boolean isCenter = attachment.point() == AttachPoint.CENTER;
			if(isCenter || (direction.x != 0 && direction.x == attachment.point().getDirectionX())
					|| (direction.y != 0 && direction.y == attachment.point().getDirectionY())) {
				final SVGPoint point = attachment.element().getPoint(isCenter ? direction.getSide() : attachment.point());
				result.add(new Terminal(Point.of(point), inward ? direction.getOpposite() : direction, bounds, inward));
			}
		}
		return result;
	}

	// DRAWING

	void draw(SVG svg, List<Point> path) {
		if(path.stream().distinct().count() < 2) {
			return; // Only one point: there is no direction
		}
		final double arrowLength_px = ARROW_MIN_LENGTH_px + ARROW_LENGTH_BY_WIDTH * m_width_px;
		final double[][] points = path.stream().map(point -> new double[]{point.x(), point.y()}).toArray(double[][]::new);
		final int last = points.length - 1;
		final List<SVGPath> arrows = new ArrayList<>();
		if(m_arrowAtEnd) {
			arrows.add(createArrow(points[last - 1], points[last], arrowLength_px));
		}
		if(m_arrowAtStart) {
			arrows.add(createArrow(points[1], points[0], arrowLength_px));
		}
		// The line stops at the base of the arrow, otherwise a thick one would be visible around its tip
		final double[] lineEnd = m_arrowAtEnd ? moveBack(points[last - 1], points[last], arrowLength_px - 1) : points[last];
		final double[] lineStart = m_arrowAtStart ? moveBack(points[1], points[0], arrowLength_px - 1) : points[0];
		points[last] = lineEnd;
		points[0] = lineStart;

		final SVGPath line = new SVGPath(points[0][0], points[0][1]);
		for(int i = 1; i < last; i++) {
			addRoundedCorner(line, points[i - 1], points[i], points[i + 1]);
		}
		line.lineAbsolute(points[last][0], points[last][1]);
		final SVGComponent styledLine = svg.add(line).withNoFillColor().withStrokeColor(m_color).withStrokeWidth(m_width_px);
		if(m_dashLength_px > 0) {
			styledLine.withStrokeDashArray(m_dashLength_px, m_dashSpace_px);
		}
		arrows.forEach(arrow -> svg.add(arrow).withStrokeColor(null).withFillColor(m_color));
	}

	private static double getDistance_px(double[] a, double[] b) {
		return Math.hypot(b[0] - a[0], b[1] - a[1]);
	}

	/** Moves the end towards the start, but not further than the middle. */
	private static double[] moveBack(double[] start, double[] end, double distance_px) {
		final double ratio = Math.min(0.5, distance_px / getDistance_px(start, end));
		return new double[]{end[0] + ratio * (start[0] - end[0]), end[1] + ratio * (start[1] - end[1])};
	}

	private static SVGPath createArrow(double[] from, double[] tip, double length_px) {
		final double distance_px = getDistance_px(from, tip);
		final double dx = length_px * (tip[0] - from[0]) / distance_px;
		final double dy = length_px * (tip[1] - from[1]) / distance_px;
		return new SVGPath(tip[0], tip[1])
				.lineAbsolute(tip[0] - dx - ARROW_HALF_WIDTH_RATIO * dy, tip[1] - dy + ARROW_HALF_WIDTH_RATIO * dx)
				.lineAbsolute(tip[0] - dx + ARROW_HALF_WIDTH_RATIO * dy, tip[1] - dy - ARROW_HALF_WIDTH_RATIO * dx)
				.close();
	}

	private static void addRoundedCorner(SVGPath line, double[] before, double[] corner, double[] after) {
		final double lengthBefore_px = getDistance_px(before, corner);
		final double lengthAfter_px = getDistance_px(corner, after);
		final double radius_px = Math.min(CORNER_RADIUS_px, Math.min(lengthBefore_px, lengthAfter_px) / 2);
		final double[] arcStart = moveBack(before, corner, radius_px);
		final double[] arcEnd = moveBack(after, corner, radius_px);
		final boolean isClockwise = (corner[0] - before[0]) * (after[1] - corner[1]) - (corner[1] - before[1]) * (after[0] - corner[0]) > 0.0;
		line.lineAbsolute(arcStart[0], arcStart[1]).arcAbsolute(radius_px, false, isClockwise, arcEnd[0], arcEnd[1]);
	}
}
