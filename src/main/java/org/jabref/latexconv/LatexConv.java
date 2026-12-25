package org.jabref.latexconv;

import java.io.IOException;
import java.text.Normalizer;
import java.util.function.UnaryOperator;

import org.jabref.latexconv.internal.HtmlEmitter;
import org.jabref.latexconv.internal.SnuggleSupport;
import org.jabref.latexconv.internal.TokenWalker;
import org.jabref.latexconv.internal.UnicodeEmitter;
import org.jabref.latexconv.internal.UnicodeToLatexConverter;

import uk.ac.ed.ph.snuggletex.SnuggleInput;
import uk.ac.ed.ph.snuggletex.SnuggleSession;

/// Converts LaTeX markup to Unicode plain text or minimal HTML, and Unicode text back to LaTeX.
///
/// All conversions are total: they never throw on malformed input and never return `null`.
/// When input cannot be converted, the original input is NFC-normalized and returned as plain
/// text: unchanged for Unicode output, `&<>`-escaped for HTML output.
public final class LatexConv {

    private LatexConv() {
    }

    /// Converts LaTeX markup to Unicode plain text using [ConversionOptions#defaults()].
    public static String toUnicode(String latex) {
        return toUnicode(latex, ConversionOptions.defaults());
    }

    /// Converts LaTeX markup to Unicode plain text: `Monta\~{n}a` → `Montaña`,
    /// `$\pi$` → `π`, `1\textsuperscript{st}` → `1ˢᵗ`.
    public static String toUnicode(String latex, ConversionOptions options) {
        return convert(latex, new UnicodeEmitter(options), UnaryOperator.identity());
    }

    /// Converts LaTeX markup to a minimal HTML fragment using [ConversionOptions#defaults()].
    public static String toHtml(String latex) {
        return toHtml(latex, ConversionOptions.defaults());
    }

    /// Converts LaTeX markup to a minimal HTML fragment: `\emph{a}` → `<em>a</em>`,
    /// `x\textsubscript{i}` → `x<sub>i</sub>`, text `&<>`-escaped. The fragment renders directly
    /// in [html-to-node](https://github.com/JabRef/html-to-node). Under
    /// [ConversionOptions.MathMode#PASSTHROUGH], math spans stay verbatim and unescaped for a
    /// downstream math renderer on successful conversion. If the whole conversion fails, the
    /// original input is NFC-normalized and `&<>`-escaped as plain text, even in passthrough mode.
    public static String toHtml(String latex, ConversionOptions options) {
        return convert(latex, new HtmlEmitter(options), LatexConv::escapeHtml);
    }

    /// Encodes Unicode plain text as LaTeX: `Montaña` → accent-command form, `π` → `$\pi$`, runs
    /// of Unicode super-/subscript characters → one merged
    /// `\textsuperscript{...}`/`\textsubscript{...}`. Characters without a mapping stay as-is.
    public static String toLatex(String unicodeText) {
        return UnicodeToLatexConverter.convert(unicodeText);
    }

    private static String convert(String latex, TokenWalker walker, UnaryOperator<String> fallback) {
        try {
            SnuggleSession session = SnuggleSupport.createSession();
            session.parseInput(new SnuggleInput(escapeBareComments(latex)));
            return Normalizer.normalize(walker.emit(session), Normalizer.Form.NFC);
        } catch (IOException | RuntimeException e) {
            // Use the original source, not parser preprocessing or partially rendered output.
            // Parse failures surface as UnsupportedLatexException, a RuntimeException.
            return fallback.apply(Normalizer.normalize(latex, Normalizer.Form.NFC));
        }
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /// Bibliography fields never carry intentional LaTeX comments, but real-world titles do
    /// contain bare `%` ("History%20Textbook"), which would swallow the rest of the line as a
    /// comment. Escape it so it reads as a literal percent sign; `\%` stays untouched.
    private static String escapeBareComments(String latex) {
        StringBuilder result = new StringBuilder(latex.length());
        boolean escaped = false;
        for (int i = 0; i < latex.length(); i++) {
            char c = latex.charAt(i);
            if (c == '%' && !escaped) {
                result.append("\\%");
            } else {
                result.append(c);
            }
            escaped = c == '\\' && !escaped;
        }
        return result.toString();
    }
}
