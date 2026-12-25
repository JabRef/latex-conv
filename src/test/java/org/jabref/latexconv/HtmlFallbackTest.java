package org.jabref.latexconv;

import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NullMarked
class HtmlFallbackTest {

    private static final List<Map.Entry<String, String>> FAILURES = List.of(
            Map.entry("<img src=x onerror=alert(1)> \\emph{broken",
                    "&lt;img src=x onerror=alert(1)&gt; \\emph{broken"),
            Map.entry("& <tag> {unclosed", "&amp; &lt;tag&gt; {unclosed"),
            Map.entry("&amp; &lt; &#60; &#x3c; {unclosed",
                    "&amp;amp; &amp;lt; &amp;#60; &amp;#x3c; {unclosed"),
            Map.entry("Cafe\u0301 & <tag> \\emph{broken", "Café &amp; &lt;tag&gt; \\emph{broken"),
            Map.entry("100% & <tag> {unclosed", "100% &amp; &lt;tag&gt; {unclosed"),
            Map.entry("\\emph{valid} <tag> \\& {unclosed",
                    "\\emph{valid} &lt;tag&gt; \\&amp; {unclosed"),
            Map.entry("$x < y & z", "$x &lt; y &amp; z"),
            Map.entry("\\(x < y", "\\(x &lt; y"),
            Map.entry("$x < y$ \\emph{broken", "$x &lt; y$ \\emph{broken"),
            Map.entry("\\begin{unsupported}Cafe\u0301 & <tag>\\end{unsupported}",
                    "\\begin{unsupported}Café &amp; &lt;tag&gt;\\end{unsupported}"));

    @ParameterizedTest
    @MethodSource("failedInputs")
    void defaultHtmlFallbackEscapesNormalizedOriginalInput(String source, String expected) {
        assertEquals(expected, LatexConv.toHtml(source));
    }

    @ParameterizedTest
    @MethodSource("failedInputsWithOptions")
    void htmlFallbackEscapesNormalizedOriginalInputForAllOptions(String source, String expected, ConversionOptions options) {
        assertEquals(expected, LatexConv.toHtml(source, options));
    }

    @ParameterizedTest
    @MethodSource("failedInputs")
    void defaultUnicodeFallbackRemainsNormalizedOriginalInput(String source, String expectedHtml) {
        assertEquals(Normalizer.normalize(source, Normalizer.Form.NFC), LatexConv.toUnicode(source));
    }

    @ParameterizedTest
    @MethodSource("failedInputsWithOptions")
    void unicodeFallbackRemainsNormalizedOriginalInputForAllOptions(String source, String expectedHtml, ConversionOptions options) {
        assertEquals(Normalizer.normalize(source, Normalizer.Form.NFC), LatexConv.toUnicode(source, options));
    }

    @ParameterizedTest
    @MethodSource("options")
    void successfulHtmlConversionDoesNotEscapeRenderedOutputAgain(ConversionOptions options) {
        assertEquals("<em>Café</em> &amp; &lt;tag&gt; &amp;amp;",
                LatexConv.toHtml("\\emph{Cafe\u0301} \\& <tag> \\&amp;", options));
    }

    @ParameterizedTest
    @MethodSource("passthroughOptions")
    void successfulPassthroughKeepsRawMathButEscapesSurroundingText(ConversionOptions options) {
        assertEquals("&lt;tag&gt; &amp; $x < y$ and \\[x > y\\]",
                LatexConv.toHtml("<tag> \\& $x < y$ and \\[x > y\\]", options));
    }

    private static Stream<Arguments> failedInputs() {
        return FAILURES.stream().map(failure -> Arguments.of(failure.getKey(), failure.getValue()));
    }

    private static Stream<Arguments> failedInputsWithOptions() {
        return FAILURES.stream().flatMap(failure -> options()
                .map(options -> Arguments.of(failure.getKey(), failure.getValue(), options)));
    }

    private static Stream<ConversionOptions> options() {
        return Stream.of(true, false).flatMap(convertScripts -> Stream.of(ConversionOptions.MathMode.values())
                .flatMap(mathMode -> Stream.of(ConversionOptions.UnknownCommandPolicy.values())
                        .map(policy -> new ConversionOptions(convertScripts, mathMode, policy))));
    }

    private static Stream<ConversionOptions> passthroughOptions() {
        return options().filter(options -> options.mathMode() == ConversionOptions.MathMode.PASSTHROUGH);
    }
}
