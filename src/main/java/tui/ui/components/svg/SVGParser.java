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

import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;
import tui.ui.UIConfigurationException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Reads the symbols of an SVG sprite. Only basic shapes and their presentation attributes are accepted: anything else is rejected instead
 * of being silently dropped, because the drawing would be wrong (or unsafe, the content being written as is in the pages).
 */
final class SVGParser {

	private static final Set<String> SHAPES = Set.of("path", "circle", "ellipse", "rect", "line", "polyline", "polygon");

	private static final Set<String> IGNORED_TAGS = Set.of("title", "desc", "metadata");

	private static final Set<String> ATTRIBUTES = Set.of(
			// Geometry
			"d", "cx", "cy", "r", "rx", "ry", "x", "y", "width", "height", "x1", "y1", "x2", "y2", "points", "pathLength", "transform",
			// Presentation
			"style", "opacity", "fill", "fill-opacity", "fill-rule", "stroke", "stroke-width", "stroke-opacity",
			"stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "stroke-dasharray", "stroke-dashoffset", "vector-effect");

	private static final Set<String> IGNORED_ATTRIBUTES = Set.of("id", "class", "role", "focusable");

	/** Attributes which define the symbol itself and make no sense on the group that replaces it. */
	private static final Set<String> SYMBOL_ATTRIBUTES = Set.of("viewBox", "preserveAspectRatio", "x", "y", "width", "height");

	/**
	 * @param group Contains the shapes and holds the attributes they inherit.
	 */
	record Symbol(SVG.ViewBox viewBox, SVGRawComponent group) {
	}

	private SVGParser() {
	}

	/**
	 * @return The symbols by id, in the order of the sprite.
	 */
	static Map<String, Symbol> parseSprite(InputStream input) throws IOException {
		final Element root = parseXML(input);
		if(!"svg".equals(root.getLocalName())) {
			throw new UIConfigurationException("Not an SVG document: root element is <%s>", root.getLocalName());
		}

		final Map<String, Symbol> result = new LinkedHashMap<>();
		final NodeList symbols = root.getElementsByTagNameNS("*", "symbol");
		for(int i = 0; i < symbols.getLength(); i++) {
			final Element symbol = (Element) symbols.item(i);
			final String id = symbol.getAttribute("id");
			if(id.isBlank()) {
				throw new UIConfigurationException("Symbol #%d of the SVG sprite has no id", i + 1);
			}
			if(result.containsKey(id)) {
				throw new UIConfigurationException("Several symbols of the SVG sprite have the same id '%s'", id);
			}
			result.put(id, parseSymbol(id, symbol));
		}
		if(result.isEmpty()) {
			throw new UIConfigurationException("The SVG sprite contains no <symbol>");
		}
		return result;
	}

	private static Element parseXML(InputStream input) throws IOException {
		try {
			final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			// No DTD, hence no external entity
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			final DocumentBuilder builder = factory.newDocumentBuilder();
			builder.setErrorHandler(new DefaultHandler()); // Otherwise errors are also printed in the console
			return builder.parse(input).getDocumentElement();
		} catch(SAXException e) {
			final UIConfigurationException exception = new UIConfigurationException("Invalid SVG document: %s", e.getMessage());
			exception.initCause(e);
			throw exception;
		} catch(ParserConfigurationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Symbol parseSymbol(String id, Element symbol) {
		final Map<String, String> attributes = parseAttributes(id, symbol, SYMBOL_ATTRIBUTES);
		final SVGRawComponent group = new SVGRawComponent(SVGGroup.JSON_TYPE, attributes);
		parseChildren(id, symbol, group);
		return new Symbol(parseViewBox(id, symbol.getAttribute("viewBox")), group);
	}

	private static void parseChildren(String symbolId, Element parent, SVGRawComponent group) {
		for(Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
			if(node instanceof Element element && !IGNORED_TAGS.contains(element.getLocalName())) {
				final String tagName = element.getLocalName();
				final boolean isGroup = SVGGroup.JSON_TYPE.equals(tagName);
				if(!isGroup && !SHAPES.contains(tagName)) {
					throw new UIConfigurationException("Symbol '%s': element <%s> is not supported", symbolId, tagName);
				}
				final SVGRawComponent component = new SVGRawComponent(tagName, parseAttributes(symbolId, element, Set.of()));
				if(isGroup) {
					parseChildren(symbolId, element, component);
				}
				group.add(component);
			}
		}
	}

	private static Map<String, String> parseAttributes(String symbolId, Element element, Set<String> attributesToSkip) {
		final Map<String, String> result = new LinkedHashMap<>();
		final NamedNodeMap attributes = element.getAttributes();
		for(int i = 0; i < attributes.getLength(); i++) {
			final Attr attribute = (Attr) attributes.item(i);
			final String name = attribute.getName();
			if(!attributesToSkip.contains(name) && !isIgnored(name)) {
				if(!ATTRIBUTES.contains(name)) {
					throw new UIConfigurationException("Symbol '%s': attribute '%s' is not supported", symbolId, name);
				}
				result.put(name, checkValue(symbolId, name, attribute.getValue()));
			}
		}
		return result;
	}

	private static boolean isIgnored(String attributeName) {
		return IGNORED_ATTRIBUTES.contains(attributeName)
				|| attributeName.equals("xmlns")
				|| attributeName.startsWith("xmlns:")
				|| attributeName.startsWith("data-")
				|| attributeName.startsWith("aria-");
	}

	/**
	 * Values are not escaped when the HTML is written, and references to other elements or files are not supported.
	 */
	private static String checkValue(String symbolId, String name, String value) {
		if(value.matches("(?s).*[\"'<>&\\\\].*") || value.toLowerCase().contains("url(")) {
			throw new UIConfigurationException("Symbol '%s': value of attribute '%s' is not supported: %s", symbolId, name, value);
		}
		return value;
	}

	private static SVG.ViewBox parseViewBox(String symbolId, String value) {
		final String[] values = value.trim().split("[\\s,]+");
		if(values.length == 4) {
			try {
				final SVG.ViewBox result = new SVG.ViewBox(Long.parseLong(values[0]), Long.parseLong(values[1]),
						Long.parseLong(values[2]), Long.parseLong(values[3]));
				if(result.width() > 0 && result.height() > 0) {
					return result;
				}
			} catch(NumberFormatException e) {
				// Same error as any other bad value
			}
		}
		throw new UIConfigurationException("Symbol '%s': viewBox must be made of 4 integers, with a positive size: '%s'", symbolId, value);
	}
}
