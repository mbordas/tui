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

package tui.ui.components.svg;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import tui.ui.UIConfigurationException;
import tui.utils.TUIColors;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * A set of icons read from an SVG sprite: a single SVG file which contains one 'symbol' element per icon. The name of an icon is the 'id'
 * of its symbol.
 * <p>
 * The sprite is read only once. An instance is immutable, so it can be shared between pages and threads.
 */
public class SVGIconSet {

	private static final String DEFAULT_SET_RESOURCE = "icons/sprite.svg";

	private final Map<String, SVGParser.Symbol> m_symbols;

	private static class DefaultSetHolder {
		private static final SVGIconSet INSTANCE = fromResource(DEFAULT_SET_RESOURCE);
	}

	private SVGIconSet(Map<String, SVGParser.Symbol> symbols) {
		m_symbols = symbols;
	}

	/**
	 * @return The icons provided with TUI.
	 */
	public static SVGIconSet defaultSet() {
		return DefaultSetHolder.INSTANCE;
	}

	/**
	 * @param resourcePath Path of the sprite in the classpath, without leading '/'.
	 */
	public static SVGIconSet fromResource(@NotNull String resourcePath) {
		try(InputStream input = SVGIconSet.class.getClassLoader().getResourceAsStream(resourcePath)) {
			if(input == null) {
				throw new UIConfigurationException("SVG sprite not found in classpath: %s", resourcePath);
			}
			return fromStream(input);
		} catch(IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static SVGIconSet fromFile(@NotNull Path file) {
		try(InputStream input = Files.newInputStream(file)) {
			return fromStream(input);
		} catch(IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * The stream is not closed by this method.
	 */
	public static SVGIconSet fromStream(@NotNull InputStream input) throws IOException {
		return new SVGIconSet(SVGParser.parseSprite(input));
	}

	/**
	 * @return The names of the icons, in the order of the sprite.
	 */
	public Set<String> getNames() {
		return Collections.unmodifiableSet(m_symbols.keySet());
	}

	public boolean contains(String name) {
		return m_symbols.containsKey(name);
	}

	/**
	 * Creates an icon with its original size, drawn with the color of the surrounding text.
	 */
	public SVG get(@NotNull String name) {
		return get(name, getSymbol(name).viewBox().height());
	}

	/**
	 * Creates an icon drawn with the color of the surrounding text.
	 */
	public SVG get(@NotNull String name, long height_px) {
		return get(name, height_px, null);
	}

	/**
	 * Creates an icon. The returned object is a new one at each call, so it can be modified freely.
	 *
	 * @param height_px The width is computed in order to keep the proportions of the icon.
	 * @param color     When null, the icon is drawn with the color of the surrounding text. A color should be given when the icon is used
	 *                  as a CSS image, like with {@link tui.ui.style.LayoutStyleSet#setIcon(SVG)}: there is no surrounding text in this
	 *                  case, so it would be black.
	 */
	public SVG get(@NotNull String name, long height_px, @Nullable Color color) {
		final SVGParser.Symbol symbol = getSymbol(name);
		final SVG.ViewBox viewBox = symbol.viewBox();
		final long width_px = Math.max(1, Math.round((double) height_px * viewBox.width() / viewBox.height()));

		final SVG result = new SVG(width_px, height_px);
		result.setViewBox(viewBox.x(), viewBox.y(), viewBox.width(), viewBox.height());
		final SVGRawComponent group = symbol.group().copy();
		if(color != null) {
			group.setCurrentColor(TUIColors.toCSSHex(color));
		}
		result.add(group);
		return result;
	}

	private SVGParser.Symbol getSymbol(String name) {
		final SVGParser.Symbol result = m_symbols.get(name);
		if(result == null) {
			throw new UIConfigurationException("No icon named '%s'. Available icons: %s", name, String.join(", ", m_symbols.keySet()));
		}
		return result;
	}
}
