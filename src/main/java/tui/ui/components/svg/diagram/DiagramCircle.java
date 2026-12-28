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
import tui.ui.components.svg.SVGCircle;
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGPoint;
import tui.ui.components.svg.diagram.ConnectorRouter.Box;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;

public class DiagramCircle extends DiagramElement {

	private final int m_centerX_px;
	private final int m_centerY_px;
	private final int m_radius_px;

	DiagramCircle(int centerX_px, int centerY_px, int radius_px, String text) {
		super(text);
		checkSize(radius_px);
		m_centerX_px = centerX_px;
		m_centerY_px = centerY_px;
		m_radius_px = radius_px;
	}

	@Override
	Box getBounds() {
		return new Box(m_centerX_px - m_radius_px, m_centerY_px - m_radius_px, m_centerX_px + m_radius_px, m_centerY_px + m_radius_px);
	}

	@Override
	Point getOrigin() {
		return new Point(m_centerX_px, m_centerY_px);
	}

	@Override
	public SVGPoint getPoint(@NotNull AttachPoint point) {
		return getPointInDirection(point.getDirectionX(), point.getDirectionY());
	}

	@Override
	SVGPoint getBorderPoint(SVGPoint target) {
		return getPointInDirection(target.x() - m_centerX_px, target.y() - m_centerY_px);
	}

	/** The center if there is no direction. */
	private SVGPoint getPointInDirection(double dx, double dy) {
		final double ratio = dx == 0.0 && dy == 0.0 ? 0.0 : m_radius_px / Math.hypot(dx, dy);
		return new SVGPoint(Math.round(m_centerX_px + ratio * dx), Math.round(m_centerY_px + ratio * dy));
	}

	@Override
	public SVGComponent createShape() {
		return new SVGCircle(m_centerX_px, m_centerY_px, m_radius_px);
	}
}
