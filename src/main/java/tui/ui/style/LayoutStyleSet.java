/* Copyright (c) 2024, Mathieu Bordas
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

package tui.ui.style;

import tui.ui.components.svg.SVG;
import tui.utils.TUIColors;

import java.awt.*;
import java.util.function.BiConsumer;

/**
 * Manages the style of an element except text style. This class manages normal style and hover style as well.
 */
public class LayoutStyleSet extends StyleSet {

	private final LayoutGenericStyleSet m_normal = new LayoutGenericStyleSet();
	private LayoutGenericStyleSet m_hover = null;

	public LayoutGenericStyleSet hover() {
		if(m_hover == null) {
			m_hover = new LayoutGenericStyleSet();
		}
		return m_hover;
	}

	public LayoutStyleSet setDisplayInlineBlock() {
		m_normal.setDisplayInlineBlock();
		return this;
	}

	public LayoutStyleSet setIcon(SVG svg) {
		m_normal.setIcon(svg);
		return this;
	}

	public LayoutStyleSet setNoBorder() {
		m_normal.setNoBorder();
		return this;
	}

	public LayoutStyleSet setBorderColor(TUIColors.ColorHSL color) {
		m_normal.setBorderColor(color);
		return this;
	}

	public LayoutStyleSet setBorderColor(Color color) {
		m_normal.setBorderColor(color);
		return this;
	}

	public LayoutStyleSet setBorderColor(String cssValue) {
		m_normal.setBorderColor(cssValue);
		return this;
	}

	public LayoutStyleSet setBorderWidth_px(int top, int right, int bottom, int left) {
		m_normal.setBorderWidth_px(top, right, bottom, left);
		return this;
	}

	public LayoutStyleSet setBorderWidth_px(int width_px) {
		m_normal.setBorderWidth_px(width_px);
		return this;
	}

	public LayoutStyleSet setBorderRadius_px(int radius_px) {
		m_normal.setBorderRadius_px(radius_px);
		return this;
	}

	public LayoutStyleSet setBorderRadius_px(int topLeftRadius_px, int topRightRadius_px, int bottomRightRadius_px,
			int bottomLeftRadius_px) {
		m_normal.setBorderRadius_px(topLeftRadius_px, topRightRadius_px, bottomRightRadius_px, bottomLeftRadius_px);
		return this;
	}

	public LayoutStyleSet setBoxShadow(int x_px, int y_px, int blurRadius_px, int spreadRadius_px, TUIColors.ColorHSL color) {
		m_normal.setBoxShadow(x_px, y_px, blurRadius_px, spreadRadius_px, color);
		return this;
	}

	public LayoutStyleSet setNoBoxShadow() {
		m_normal.setNoBoxShadow();
		return this;
	}

	public LayoutStyleSet setCursorPointingHand() {
		m_normal.setCursorPointingHand();
		return this;
	}

	public LayoutStyleSet setBackgroundColor(String cssValue) {
		m_normal.setBackgroundColor(cssValue);
		return this;
	}

	public LayoutStyleSet setBackgroundColor(Color color) {
		m_normal.setBackgroundColor(color);
		return this;
	}

	public LayoutStyleSet setBackgroundColor(TUIColors.ColorHSL color) {
		m_normal.setBackgroundColor(color);
		return this;
	}

	public LayoutStyleSet setNoBackground() {
		m_normal.setNoBackground();
		return this;
	}

	public LayoutStyleSet setPadding(int top, int right, int bottom, int left) {
		m_normal.setPadding(top, right, bottom, left);
		return this;
	}

	public LayoutStyleSet setMargin(int top, int right, int bottom, int left) {
		m_normal.setMargin(top, right, bottom, left);
		return this;
	}

	public LayoutStyleSet setWidth_px(int width_px) {
		m_normal.setWidth_px(width_px);
		return this;
	}

	public LayoutStyleSet setWidth_percent(int width_percent) {
		m_normal.setWidth_percent(width_percent);
		return this;
	}

	public LayoutStyleSet setWidthAuto() {
		m_normal.setWidthAuto();
		return this;
	}

	public LayoutStyleSet setWidthFitContent() {
		m_normal.setWidthFitContent();
		return this;
	}

	public LayoutStyleSet setHeight_px(int height_px) {
		m_normal.setHeight_px(height_px);
		return this;
	}

	public LayoutStyleSet setHeight_percent(int height_percent) {
		m_normal.setHeight_percent(height_percent);
		return this;
	}

	public LayoutStyleSet setAvoidPageBreak() {
		m_normal.setAvoidPageBreak();
		return this;
	}

	@Override
	<T> void apply(T node, BiConsumer<T, StyleSet.Property> setter, BiConsumer<T, StyleSet.Property> setterHover) {
		m_normal.apply(node, setter);

		if(m_hover != null) {
			m_hover.apply(node, setterHover);
		}
	}

}
