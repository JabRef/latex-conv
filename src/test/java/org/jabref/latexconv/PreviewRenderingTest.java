package org.jabref.latexconv;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NullMarked
class PreviewRenderingTest {

    private static final ConversionOptions PREVIEW = ConversionOptions.defaults()
            .withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.UNWRAP_OR_NAME);

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            \\unknown | unknown
            before \\unknown after | before unknown after
            \\unknown{content} | content
            \\unknown{one}{two} | onetwo
            \\unknown{} | ''
            \\unknown{}after | after
            \\unknown{{}} | ''
            \\unknown{\\nested} | nested
            \\unknown{\\nested{}} | ''
            \\unknown{\\'e \\alpha} | é α
            $x \\unknown y$ | x unknown y
            $x\\unknown{}y$ | xy
            \\unknown{one} {two} | one two
            \\fbox{\\'e} | é
            \\fbox{} | ''
            \\unknown {one} | one
            \\unknown {}after | after
            \\unknown   {\\'e \\alpha} | é α
            \\unknown {one}{two} | onetwo
            before \\unknown {}after | before after
            $x\\unknown {one}y$ | xoney
            $x \\unknown {one} y$ | x one y
            \\unknown {\\nested {one}} | one
            """)
    void previewUnwrapsArgumentsOrUsesBareName(String input, String expected) {
        assertEquals(expected, LatexConv.toUnicode(input, PREVIEW));
        assertEquals(expected, LatexConv.toHtml(input, PREVIEW));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\unknown\t{one}", "\\unknown\n{one}", "\\unknown \n\t {one}"})
    void previewIgnoresWhitespaceBeforeFirstArgument(String input) {
        assertEquals("one", LatexConv.toUnicode(input, PREVIEW));
        assertEquals("one", LatexConv.toHtml(input, PREVIEW));
    }

    @Test
    void rawMathPassthroughIsNotRewrittenWhenJoiningGeneratedStyleRuns() {
        ConversionOptions options = PREVIEW.withMathMode(ConversionOptions.MathMode.PASSTHROUGH);
        assertEquals("<i>a </i>$<i>x</i><i>y</i>$<i> c</i>",
                LatexConv.toHtml("\\textit{a $<i>x</i><i>y</i>$ c}", options));
    }

    @ParameterizedTest
    @EnumSource(ConversionOptions.UnknownCommandPolicy.class)
    void supportedLogosAreTextRegardlessOfUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy policy) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy);
        assertEquals("TeX LaTeX BibTeX", LatexConv.toUnicode("{\\TeX} {\\LaTeX} {\\BibTeX}", options));
        assertEquals("TeX LaTeX BibTeX", LatexConv.toHtml("{\\TeX} {\\LaTeX} {\\BibTeX}", options));
        assertEquals("<em>The TeX Book.</em>", LatexConv.toHtml("{\\em The {\\TeX} Book.}", options));
        assertEquals("<i>LaTeX</i> <b>BibTeX</b>", LatexConv.toHtml("\\textit{\\LaTeX} \\textbf{\\BibTeX}", options));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            \\textit{A\\'e\\alpha Z} | <i>Aéα Z</i>
            {\\em The {\\TeX} Book.} | <em>The TeX Book.</em>
            \\textbf{A\\unknown B} | <b>Aunknown B</b>
            \\textit{A\\unknown{\\'e}Z} | <i>AéZ</i>
            \\textit{A\\unknown{}Z} | <i>AZ</i>
            \\textit{A\\unknown {\\'e}Z} | <i>AéZ</i>
            \\textit{A\\textbf{B\\'e\\alpha}C} | <i>A<b>Béα</b>C</i>
            \\textbf{\\textsc{L{\\'o}pez} \\LaTeX} | <b><span style="font-variant: small-caps">López</span> LaTeX</b>
            \\textit{\\={a}} | <i>ā</i>
            \\'{\\textit{a}} | <i>á</i>
            \\textit{\\unknown{<tag> \\& \\&amp;}} | <i>&lt;tag&gt; &amp; &amp;amp;</i>
            \\'{\\textbf{\\&}} | <b>&amp;́</b>
            \\textbf{\\'{\\unknown}} | <b>únknown</b>
            \\textit{\\'{\\unknown{}}} | <i>́</i>
            \\textbf{\\AA \\L \\&} | <b>Å Ł &amp;</b>
            """)
    void htmlStylesCoverWholeScopesWithoutTransformingTags(String input, String expected) {
        assertEquals(expected, LatexConv.toHtml(input, PREVIEW));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {\\it a{\\rm b}c} | <i>a</i>b<i>c</i>
            \\textit{a\\textrm{b}c} | <i>a</i>b<i>c</i>
            \\textbf{a{\\rm b}c} | <b>a</b>b<b>c</b>
            \\textit{a $\\mathrm{b}$ c} | <i>a </i>b<i> c</i>
            \\textit{a $b$ c} | <i>a </i>b<i> c</i>
            \\textit{a \\textsuperscript{$\\mathrm{b}$} c} | <i>a </i><sup>b</sup><i> c</i>
            \\textit{a\\textbf{b\\textrm{c}d}e} | <i>a<b>b</b></i>c<i><b>d</b>e</i>
            \\textit{a\\textrm{\\TeX \\'e}c} | <i>a</i>TeX é<i>c</i>
            \\textit{a\\textrm{\\unknown}c} | <i>a</i>unknown<i>c</i>
            \\textit{a\\textrm{\\textbf{b}}c} | <i>a</i><b>b</b><i>c</i>
            \\textsc{a\\textrm{b}c} | <span style="font-variant: small-caps">a</span>b<span style="font-variant: small-caps">c</span>
            """)
    void effectiveRomanResetsAndMathBoundariesSuspendEnclosingHtmlStyles(String input, String expected) {
        assertEquals(expected, LatexConv.toHtml(input, PREVIEW));
        assertEquals(expected.replace("unknown", "\\unknown"), LatexConv.toHtml(input));
    }

    @ParameterizedTest
    @EnumSource(value = ConversionOptions.UnknownCommandPolicy.class, names = {"KEEP_COMMAND", "UNWRAP", "DROP"})
    void whitespaceBeforeUnknownArgumentsDoesNotChangeExistingPolicies(ConversionOptions.UnknownCommandPolicy policy) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy);
        String command = policy == ConversionOptions.UnknownCommandPolicy.KEEP_COMMAND ? "\\unknown" : "";
        assertEquals(command + " one", LatexConv.toUnicode("\\unknown {one}", options));
        assertEquals(command + " one", LatexConv.toHtml("\\unknown {one}", options));
        assertEquals(command + " after", LatexConv.toUnicode("\\unknown {}after", options));
        assertEquals(command + " after", LatexConv.toHtml("\\unknown {}after", options));
    }

    @Test
    void unicodeDefaultsAndExistingPoliciesStayUnchanged() {
        assertEquals(ConversionOptions.UnknownCommandPolicy.KEEP_COMMAND, ConversionOptions.defaults().unknownCommandPolicy());
        assertEquals("before \\unknown{\\'e \\alpha} after", LatexConv.toUnicode("before \\unknown{\\'e \\alpha} after"));
        assertEquals("𝑎𝑒\u0301α", LatexConv.toUnicode("\\textit{a\\'e\\alpha}"));
        assertEquals("", LatexConv.toUnicode("\\unknown", ConversionOptions.defaults()
                .withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.UNWRAP)));
        assertEquals("", LatexConv.toUnicode("\\unknown{content}", ConversionOptions.defaults()
                .withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.DROP)));
    }
}
