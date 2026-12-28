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

import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGGroup;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * What the chart builders have in common, so that all the charts look the same.
 */
final class ChartStyle {

	static final ColorHSL DEFAULT_PALETTE_START = new ColorHSL(225, 60, 42);
	static final ColorHSL DEFAULT_PALETTE_END = new ColorHSL(15, 60, 42);

	static final Color TEXT_COLOR = new Color(50, 50, 50);
	static final Color SECONDARY_TEXT_COLOR = new Color(110, 110, 110);
	static final Color GRID_COLOR = new Color(230, 230, 230);

	private static final int DEFAULT_FONT_SIZE_px = 16;
	private static final double AVERAGE_CHARACTER_WIDTH_em = 0.56;

	private static final float TOOLTIP_FONT_SIZE_em = 0.8f;
	private static final int TOOLTIP_ROW_HEIGHT_px = 16;
	private static final int TOOLTIP_PADDING_px = 8;
	private static final int TOOLTIP_DISTANCE_px = 6;

	/** Space needed above a point to draw a tooltip. */
	static final int TOOLTIP_TOTAL_HEIGHT_px = 2 * TOOLTIP_ROW_HEIGHT_px + TOOLTIP_PADDING_px + TOOLTIP_DISTANCE_px;

	private ChartStyle() {
	}

	/**
	 * Interpolates the colors between the given ones, then makes one color out of two lighter.
	 */
	static List<ColorHSL> computeColors(ColorHSL start, ColorHSL end, int size, int lighter_percent) {
		if(size < 2) {
			return List.of(start);
		}
		final List<ColorHSL> result = new ArrayList<>();
		for(ColorHSL color : TUIColors.palette(start, end, size)) {
			result.add(result.size() % 2 == 0 ? color : color.lighter(lighter_percent));
		}
		return result;
	}

	static SVGComponent createText(long x_px, long y_px, String text, SVGText.Anchor anchor, float fontSize_em, Color color) {
		return new SVGText(x_px, y_px, text, anchor, SVGText.DominantBaseline.MIDDLE).withFontSize_em(fontSize_em)
				.withStrokeColor(null)
				.withFillColor(color);
	}

	/**
	 * Draws a tooltip with a title and one value above the given point, or below if there is not enough space.
	 */
	static void addTooltip(SVGGroup group, double centerX_px, double y_px, String title, String value, int svgWidth_px) {
		final int boxWidth_px = 2 * TOOLTIP_PADDING_px
				+ Math.max(estimateWidth_px(title, TOOLTIP_FONT_SIZE_em), estimateWidth_px(value, TOOLTIP_FONT_SIZE_em));
		final int boxHeight_px = 2 * TOOLTIP_ROW_HEIGHT_px + TOOLTIP_PADDING_px;
		final long boxX_px = Math.max(0, Math.min(svgWidth_px - boxWidth_px, Math.round(centerX_px - boxWidth_px / 2.0)));
		final long aboveY_px = Math.round(y_px) - TOOLTIP_DISTANCE_px - boxHeight_px;
		final long boxY_px = aboveY_px >= 0 ? aboveY_px : Math.round(y_px) + TOOLTIP_DISTANCE_px;

		group.add(new SVGRectangle(boxX_px, boxY_px, boxWidth_px, boxHeight_px).withCornerRadius(4, 4))
				.withFillColor(Color.WHITE).withFillOpacity(0.95)
				.withStrokeColor(GRID_COLOR);
		final long firstRowY_px = boxY_px + TOOLTIP_PADDING_px / 2 + TOOLTIP_ROW_HEIGHT_px / 2;
		group.add(createText(boxX_px + TOOLTIP_PADDING_px, firstRowY_px, title, SVGText.Anchor.START, TOOLTIP_FONT_SIZE_em,
				SECONDARY_TEXT_COLOR));
		group.add(createText(boxX_px + TOOLTIP_PADDING_px, firstRowY_px + TOOLTIP_ROW_HEIGHT_px, value, SVGText.Anchor.START,
				TOOLTIP_FONT_SIZE_em, TEXT_COLOR));
	}

	/** The real width is only known by the browser. */
	static int estimateWidth_px(String text, float fontSize_em) {
		return (int) Math.ceil(text.length() * AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px);
	}

	static String shorten(String label, int maxWidth_px, float fontSize_em) {
		if(estimateWidth_px(label, fontSize_em) <= maxWidth_px) {
			return label;
		}
		final int maxLength = (int) (maxWidth_px / (AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px));
		return label.substring(0, Math.min(label.length(), Math.max(0, maxLength - 1))).stripTrailing() + "\u2026";
	}
}
