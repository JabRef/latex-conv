package org.jabref.latexconv.internal;

import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jabref.latexconv.ConversionOptions;

import org.jspecify.annotations.Nullable;
import uk.ac.ed.ph.snuggletex.definitions.ComputedStyle;

/// Renders the token tree as a minimal HTML fragment: text styles become `<i>`/`<em>`/`<b>`/
/// `<code>`, scripts become `<sub>`/`<sup>`, text is `&<>`-escaped. Under
/// [ConversionOptions.MathMode#PASSTHROUGH] math spans stay verbatim and unescaped so a
/// downstream math renderer can pick them up.
public final class HtmlEmitter extends TokenWalker {

    private static final Pattern HTML_PART_PATTERN = Pattern.compile("<[^>]*>|&(?:amp|lt|gt);|[^<&]+|[<&]");

    public HtmlEmitter(ConversionOptions options) {
        super(options);
    }

    @Override
    protected void appendText(StringBuilder out, String text, @Nullable ComputedStyle style) {
        String tag = style == null ? null : switch (style.getFontFamily()) {
            case IT, SL -> "i";
            case EM -> "em";
            case BF -> "b";
            case TT -> "code";
            default -> null;
        };
        if (tag == null) {
            appendPlain(out, text);
        } else {
            out.append('<').append(tag).append('>');
            appendPlain(out, text);
            out.append("</").append(tag).append('>');
        }
    }

    @Override
    protected void appendPlain(StringBuilder out, String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                default -> out.append(c);
            }
        }
    }

    @Override
    protected void appendScript(StringBuilder out, String renderedContent, boolean superscript) {
        String tag = superscript ? "sup" : "sub";
        out.append('<').append(tag).append('>').append(renderedContent).append("</").append(tag).append('>');
    }

    @Override
    protected void appendQuoted(StringBuilder out, String renderedContent) {
        out.append('“').append(renderedContent).append('”');
    }

    @Override
    protected void appendEmphasized(StringBuilder out, String renderedContent) {
        out.append("<em>").append(renderedContent).append("</em>");
    }

    @Override
    protected void appendSmallCaps(StringBuilder out, String renderedContent) {
        out.append("<span style=\"font-variant: small-caps\">").append(renderedContent).append("</span>");
    }

    @Override
    protected void appendMathPassthrough(StringBuilder out, String source) {
        out.append(source);
    }

    @Override
    protected String applyCombining(String base, String combining) {
        return transformText(base, text -> super.applyCombining(text, combining), true);
    }

    @Override
    protected void appendMappedStyle(StringBuilder out, String text, String styleCommandName) {
        out.append(transformText(text, content -> mapThroughStyle(content, styleCommandName), false));
    }

    /// Nested walks already contain generated tags and escaped text. Transform only their text,
    /// otherwise an accent or mathematical alphabet would modify the tag names themselves.
    private String transformText(String fragment, UnaryOperator<String> transform, boolean firstOnly) {
        StringBuilder result = new StringBuilder();
        Matcher parts = HTML_PART_PATTERN.matcher(fragment);
        boolean transformed = false;
        while (parts.find()) {
            String part = parts.group();
            if (part.charAt(0) == '<' || (firstOnly && transformed)) {
                result.append(part);
                continue;
            }
            String text = switch (part) {
                case "&amp;" -> "&";
                case "&lt;" -> "<";
                case "&gt;" -> ">";
                default -> part;
            };
            appendPlain(result, transform.apply(text));
            transformed = true;
        }
        if (firstOnly && !transformed) {
            appendPlain(result, transform.apply(""));
        }
        return result.toString();
    }

    @Override
    protected boolean scriptsAsSource() {
        // Scripts always render as <sub>/<sup> tags: the HTML fragment is for display, not for
        // round-tripping back to LaTeX
        return false;
    }
}
