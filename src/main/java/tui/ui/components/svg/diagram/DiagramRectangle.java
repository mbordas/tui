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
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGPoint;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.diagram.ConnectorRouter.Box;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;

public class DiagramRectangle extends DiagramElement {

	private static final int DEFAULT_CORNER_RADIUS_px = 4;

	private final Box m_bounds;
	private int m_cornerRadius_px = DEFAULT_CORNER_RADIUS_px;

	DiagramRectangle(int x_px, int y_px, int width_px, int height_px, String text) {
		super(text);
		checkSize(width_px);
		checkSize(height_px);
		m_bounds = new Box(x_px, y_px, x_px + width_px, y_px + height_px);
	}

	public DiagramRectangle withCornerRadius(int radius_px) {
		m_cornerRadius_px = radius_px;
		return this;
	}

	@Override
	Box getBounds() {
		return m_bounds;
	}

	@Override
	Point getOrigin() {
		return new Point(m_bounds.left(), m_bounds.top());
	}

	@Override
	public SVGPoint getPoint(@NotNull AttachPoint point) {
		return new SVGPoint(getCoordinate(m_bounds.left(), m_bounds.right(), point.getDirectionX()),
				getCoordinate(m_bounds.top(), m_bounds.bottom(), point.getDirectionY()));
	}

	private static long getCoordinate(int start_px, int end_px, int direction) {
		return direction < 0 ? start_px : direction > 0 ? end_px : (start_px + end_px) / 2;
	}

	@Override
	SVGPoint getBorderPoint(SVGPoint target) {
		final SVGPoint center = getPoint(AttachPoint.CENTER);
		final double dx = target.x() - center.x();
		final double dy = target.y() - center.y();
		if(dx == 0.0 && dy == 0.0) {
			return center;
		}
		final double ratio = Math.min((m_bounds.right() - m_bounds.left()) / 2.0 / Math.abs(dx),
				(m_bounds.bottom() - m_bounds.top()) / 2.0 / Math.abs(dy)); // Infinite when there is no difference
		return new SVGPoint(Math.round(center.x() + ratio * dx), Math.round(center.y() + ratio * dy));
	}

	@Override
	public SVGComponent createShape() {
		return new SVGRectangle(m_bounds.left(), m_bounds.top(), m_bounds.right() - m_bounds.left(), m_bounds.bottom() - m_bounds.top())
				.withCornerRadius(m_cornerRadius_px, m_cornerRadius_px);
	}
}
