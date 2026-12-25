package org.jabref.latexconv.internal;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jabref.latexconv.ConversionOptions;

import org.jspecify.annotations.Nullable;
import uk.ac.ed.ph.snuggletex.definitions.ComputedStyle;
import uk.ac.ed.ph.snuggletex.tokens.FlowToken;

/// Renders the token tree as a minimal HTML fragment: text styles become `<i>`/`<em>`/`<b>`/
/// `<code>`, scripts become `<sub>`/`<sup>`, text is `&<>`-escaped. Under
/// [ConversionOptions.MathMode#PASSTHROUGH] math spans stay verbatim and unescaped so a
/// downstream math renderer can pick them up.
public final class HtmlEmitter extends TokenWalker {

    private static final Pattern HTML_PART_PATTERN = Pattern.compile("<[^>]*>|&(?:amp|lt|gt);|[^<&]+|[<&]");

    private static final Map<String, String> STYLE_BOUNDARIES = Map.of(
            "</i>", "<i>",
            "</em>", "<em>",
            "</b>", "<b>",
            "</code>", "<code>",
            "</span>", "<span style=\"font-variant: small-caps\">");

    private @Nullable ComputedStyle tokenStyle;
    private boolean inMath;

    public HtmlEmitter(ConversionOptions options) {
        super(options);
    }

    @Override
    protected int emitToken(List<FlowToken> tokens, int index, StringBuilder out) {
        ComputedStyle enclosingStyle = tokenStyle;
        tokenStyle = tokens.get(index).getComputedStyle();
        StringBuilder rendered = new StringBuilder();
        int next;
        try {
            next = super.emitToken(tokens, index, rendered);
        } finally {
            tokenStyle = enclosingStyle;
        }
        appendRendered(out, rendered.toString());
        return next;
    }

    @Override
    protected void appendText(StringBuilder out, String text, @Nullable ComputedStyle style) {
        StringBuilder escaped = new StringBuilder();
        appendEscaped(escaped, text);
        String rendered = escaped.toString();
        ComputedStyle.FontFamily previousFamily = null;
        for (ComputedStyle current = style; current != null; current = current.getParentStyle()) {
            ComputedStyle.FontFamily family = current.getFontFamily();
            if (family == ComputedStyle.FontFamily.RM || family == ComputedStyle.FontFamily.NORMAL) {
                break;
            }
            if (family != previousFamily) {
                StringBuilder wrapped = new StringBuilder();
                appendStyle(wrapped, rendered, current);
                rendered = wrapped.toString();
            }
            previousFamily = family;
            // Math alphabets are handled by the conversion table, not inherited text fonts.
            if (inMath) {
                break;
            }
        }
        appendRendered(out, rendered);
    }

    @Override
    protected String walkMath(List<FlowToken> tokens) {
        boolean enclosingMath = inMath;
        ComputedStyle enclosingStyle = tokenStyle;
        inMath = true;
        tokenStyle = null;
        try {
            return walk(tokens);
        } finally {
            inMath = enclosingMath;
            tokenStyle = enclosingStyle;
        }
    }

    @Override
    protected String walkStyled(List<FlowToken> tokens, ComputedStyle style) {
        return walk(tokens);
    }

    private void appendStyle(StringBuilder out, String renderedContent, ComputedStyle style) {
        if (renderedContent.isEmpty()) {
            return;
        }

        String tag = switch (style.getFontFamily()) {
            case IT, SL -> "i";
            case EM -> "em";
            case BF -> "b";
            case TT -> "code";
            default -> null;
        };
        if (style.getFontFamily() == ComputedStyle.FontFamily.SC) {
            appendSmallCaps(out, renderedContent);
        } else if (tag == null) {
            out.append(renderedContent);
        } else {
            out.append('<').append(tag).append('>').append(renderedContent).append("</").append(tag).append('>');
        }
    }

    @Override
    protected void appendPlain(StringBuilder out, String text) {
        appendText(out, text, tokenStyle);
    }

    /// Only join matching generated wrappers at fragment boundaries. Escaped source text and
    /// the interiors of raw math passthrough fragments are never inspected or rewritten.
    private void appendRendered(StringBuilder out, String rendered) {
        int end = out.length();
        int start = 0;
        boolean joined;
        do {
            joined = false;
            for (Map.Entry<String, String> boundary : STYLE_BOUNDARIES.entrySet()) {
                String close = boundary.getKey();
                String open = boundary.getValue();
                if (end >= close.length()
                        && out.substring(end - close.length(), end).equals(close)
                        && rendered.startsWith(open, start)) {
                    end -= close.length();
                    start += open.length();
                    joined = true;
                    break;
                }
            }
        } while (joined);
        out.setLength(end);
        out.append(rendered, start, rendered.length());
    }

    private void appendEscaped(StringBuilder out, String text) {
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
        appendPlain(out, "“");
        appendRendered(out, renderedContent);
        appendPlain(out, "”");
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
        if (base.isEmpty()) {
            StringBuilder out = new StringBuilder();
            appendPlain(out, combining);
            return out.toString();
        }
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
            appendEscaped(result, transform.apply(text));
            transformed = true;
        }
        if (firstOnly && !transformed) {
            appendEscaped(result, transform.apply(""));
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
