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

package tui.html;

import tui.ui.style.StyleSet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class HTMLNode {

	public static boolean PRETTY_PRINT = false;

	// https://developer.mozilla.org/en-US/docs/Glossary/Void_element
	public static final List<String> VOID_TAGS = List.of("area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta",
			"param", "source", "track", "wbr");

	/** The browsers don't decode the escaped characters inside these elements. Their content must never come from a user. */
	private static final List<String> RAW_TEXT_TAGS = List.of("script", "style");

	private boolean m_isRoot = false;
	private String m_tagName;
	private final Map<String, String> m_attributes = new LinkedHashMap<>();
	private final Map<String, String> m_styleProperties = new TreeMap<>();
	private final Map<String, String> m_stylePropertiesHover = new TreeMap<>();
	private final List<HTMLNode> m_children = new ArrayList<>();
	private StringBuilder m_text = new StringBuilder();
	private int m_prettyPrintDepth = 0;
	private boolean m_decorateAttributesWithSimpleQuotes = false;
	private boolean m_decorateNewLineWithBR = true;

	public HTMLNode(String tagName) {
		m_tagName = tagName;
	}

	public String getTagName() {
		return m_tagName;
	}

	public HTMLNode setTagName(String tagName) {
		m_tagName = tagName;
		return this;
	}

	public void setRoot(boolean isRoot) {
		m_isRoot = isRoot;
	}

	public void setPrettyPrintDepth(int depth) {
		m_prettyPrintDepth = depth;
		for(HTMLNode child : m_children) {
			child.setPrettyPrintDepth(depth + 1);
		}
	}

	public HTMLNode setClass(String className) {
		return setAttribute("class", className);
	}

	public HTMLNode addClass(String className) {
		if(m_attributes.containsKey("class")) {
			m_attributes.put("class", m_attributes.get("class") + " " + className);
		} else {
			setClass(className);
		}
		return this;
	}

	public HTMLNode setStyleProperty(String key, String value) {
		m_styleProperties.put(key, value);
		return this;
	}

	public HTMLNode setStyleProperties(Map<String, String> properties) {
		m_styleProperties.putAll(properties);
		return this;
	}

	public HTMLNode setStylePropertyHover(String key, String value) {
		m_stylePropertiesHover.put(key, value);
		return this;
	}

	public HTMLNode setAttribute(String name, String value) {
		m_attributes.put(name, value);
		return this;
	}

	public HTMLNode setAttribute(String name, boolean value) {
		m_attributes.put(name, String.valueOf(value));
		return this;
	}

	public HTMLNode setAttribute(String name, int value) {
		m_attributes.put(name, String.valueOf(value));
		return this;
	}

	public HTMLNode setAttribute(String name, long value) {
		m_attributes.put(name, String.valueOf(value));
		return this;
	}

	public HTMLNode removeAttribute(String name) {
		m_attributes.remove(name);
		return this;
	}

	public void setDecorateAttributesWithSimpleQuotes(boolean enabled) {
		m_decorateAttributesWithSimpleQuotes = enabled;
	}

	public void setDecorateNewLineWithBR(boolean enabled) {
		m_decorateNewLineWithBR = enabled;
	}

	public HTMLNode setText(String text) {
		m_text = new StringBuilder();
		m_text.append(text);
		return this;
	}

	public HTMLNode appendText(String format, Object... args) {
		if(args.length > 0) {
			m_text.append(String.format(format, args));
		} else {
			m_text.append(format);
		}
		return this;
	}

	public HTMLNode createChild(String name) {
		final HTMLNode result = new HTMLNode(name);
		return append(result);
	}

	public HTMLNode append(HTMLNode node) {
		assert node != this;
		m_children.add(node);
		node.setPrettyPrintDepth(m_prettyPrintDepth + 1);
		return node;
	}

	public HTMLNode getDescendant(String path) {
		final int indexOfEndOfFirstWord = path.indexOf("/");
		final String name;
		if(indexOfEndOfFirstWord >= 0) {
			name = path.substring(0, indexOfEndOfFirstWord);
		} else {
			name = path;
		}
		for(HTMLNode child : m_children) {
			if(child.m_tagName.equals(name)) {
				return child;
			}
		}

		return null;
	}

	public String toHTML() {
		final StringBuilder result = new StringBuilder();

		if(m_isRoot) {
			result.append("<!DOCTYPE html><?xml version='1.0' encoding='UTF-8'?>");
			endOfTag(result);
		}

		prettyPrintTab(result).append("<").append(m_tagName);
		for(Map.Entry<String, String> attribute : m_attributes.entrySet()) {
			result.append(" ").append(attribute.getKey());
			if(attribute.getValue() != null) {
				final String value = isLink(attribute.getKey()) ? HTMLEscaper.sanitizeURL(attribute.getValue()) : attribute.getValue();
				final char quote = m_decorateAttributesWithSimpleQuotes ? '\'' : '"';
				result.append("=").append(quote).append(HTMLEscaper.escapeAttribute(value, quote)).append(quote);
			}
		}

		if(!m_styleProperties.isEmpty()) {
			result.append(" style")
					.append("=\"")
					.append(HTMLEscaper.escapeAttribute(StyleSet.computeStyleAttribute(m_styleProperties), '"'))
					.append("\"");
		}
		if(!m_stylePropertiesHover.isEmpty()) {
			final StringBuilder onmouseover = new StringBuilder();
			final StringBuilder onmouseout = new StringBuilder();
			for(Map.Entry<String, String> hoverProperty : m_stylePropertiesHover.entrySet()) {
				final String key = hoverProperty.getKey();
				onmouseover.append("this.style.setProperty('")
						.append(key)
						.append("','")
						.append(HTMLEscaper.escapeStyleForJavascript(hoverProperty.getValue()))
						.append("');");

				if(m_styleProperties.containsKey(key)) {
					onmouseout.append("this.style.setProperty('")
							.append(key)
							.append("','")
							.append(HTMLEscaper.escapeStyleForJavascript(m_styleProperties.get(key)))
							.append("');");
				} else {
					onmouseout.append("this.style.removeProperty('")
							.append(key)
							.append("');");
				}
			}
			result.append(" onmouseover=\"").append(HTMLEscaper.escapeAttribute(onmouseover.toString(), '"'))
					.append("\" onmouseout=\"").append(HTMLEscaper.escapeAttribute(onmouseout.toString(), '"'))
					.append("\"");
		}

		if(m_text.isEmpty()
				&& m_children.isEmpty()
				// script node must have both opening and closing xml tags https://www.w3.org/TR/xhtml1/#h-4.8
				&& !"script".equals(m_tagName)
				// textarea must have both opening and closing xml tags https://www.w3.org/MarkUp/html-spec/Elements/TEXTAREA.html
				&& !"textarea".equals(m_tagName)
		) {
			// Empty node
			if(VOID_TAGS.contains(m_tagName)) {
				result.append(">"); // HTML5 standard
				endOfTag(result);
			} else {
				result.append("></")
						.append(m_tagName)
						.append(">");
				endOfTag(result);
			}

		} else {
			// Node with content
			result.append(">"); // ending node's opening tag

			if(!m_text.isEmpty()) {
				final String text = RAW_TEXT_TAGS.contains(m_tagName) ? m_text.toString() : HTMLEscaper.escapeText(m_text.toString());
				if(m_decorateNewLineWithBR) {
					result.append(text.replaceAll("\\n", "<br/>"));
				} else {
					result.append(text);
				}
			} else {
				endOfTag(result);
			}

			for(HTMLNode child : m_children) {
				result.append(child.toHTML());
			}

			if(m_text.isEmpty()) {
				prettyPrintTab(result);
			}
			result.append("</").append(m_tagName).append(">");
			endOfTag(result);
		}
		return result.toString();
	}

	/**
	 * @return true when the browser opens the value of the attribute as a page, so it could execute some code.
	 */
	private boolean isLink(String attributeName) {
		return ("a".equals(m_tagName) && "href".equals(attributeName))
				|| "action".equals(attributeName)
				|| "formaction".equals(attributeName);
	}

	private StringBuilder prettyPrintTab(StringBuilder builder) {
		if(PRETTY_PRINT) {
			builder.append("  ".repeat(Math.max(0, m_prettyPrintDepth)));
		}
		return builder;
	}

	public static void endOfTag(StringBuilder builder) {
		if(PRETTY_PRINT) {
			builder.append("\n");
		}
	}

}
