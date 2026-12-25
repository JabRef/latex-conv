package org.jabref.latexconv;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConversionOptionsTest {

    @Test
    void superscriptStaysVerbatimWithScriptsDisabled() {
        // JabRef issue #3644: Unicode superscripts cannot round-trip back to LaTeX
        ConversionOptions options = ConversionOptions.defaults().withConvertScripts(false);
        assertEquals("BPEL\\textsuperscript{light}", LatexConv.toUnicode("BPEL\\textsuperscript{light}", options));
    }

    @Test
    void superscriptConvertsWithScriptsEnabled() {
        assertEquals("BPELˡⁱᵍʰᵗ", LatexConv.toUnicode("BPEL\\textsuperscript{light}"));
    }

    @Test
    void mathPassthroughKeepsSourceVerbatim() {
        ConversionOptions options = ConversionOptions.defaults().withMathMode(ConversionOptions.MathMode.PASSTHROUGH);
        assertEquals("Formula $E=mc^2$ here", LatexConv.toUnicode("Formula $E=mc^2$ here", options));
    }

    @Test
    void mathUnicodeConvertsScripts() {
        assertEquals("E=mc²", LatexConv.toUnicode("$E=mc^2$"));
    }

    @Test
    void nestedScriptsUseAvailableScriptCharacters() {
        // JabRef PR #16203 corpus: inner subscript survives inside the outer superscript
        assertEquals("xᵈ₁", LatexConv.toUnicode("$x^{d_1}$"));
    }

    @Test
    void unknownCommandUnwrapKeepsContent() {
        ConversionOptions options = ConversionOptions.defaults()
                .withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.UNWRAP);
        assertEquals("bbbb", LatexConv.toUnicode("\\aaaa{bbbb}", options));
    }

    @Test
    void unknownCommandDropRemovesEverything() {
        ConversionOptions options = ConversionOptions.defaults()
                .withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.DROP);
        assertEquals("", LatexConv.toUnicode("\\aaaa{bbbb}", options));
    }

    @ParameterizedTest
    @MethodSource("unknownCommandCases")
    void unknownCommandPoliciesPreserveSurroundingContent(String input,
                                                        ConversionOptions.UnknownCommandPolicy policy,
                                                        String expected) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy);
        assertEquals(expected, LatexConv.toUnicode(input, options));
        assertEquals(expected, LatexConv.toHtml(input, options));
    }

    private static Stream<Arguments> unknownCommandCases() {
        return Stream.of(
                unknownCommandCase("Readable text before \\aaaa{bbbb} and after",
                        "Readable text before \\aaaa{bbbb} and after", "Readable text before bbbb and after", "Readable text before  and after"),
                unknownCommandCase("\\aaaa{bbbb}", "\\aaaa{bbbb}", "bbbb", ""),
                unknownCommandCase("\\aaaa{bbbb} after", "\\aaaa{bbbb} after", "bbbb after", " after"),
                unknownCommandCase("before \\aaaa{bbbb}", "before \\aaaa{bbbb}", "before bbbb", "before "),
                unknownCommandCase("before  \\aaaa{b}  after", "before  \\aaaa{b}  after", "before  b  after", "before    after"),
                unknownCommandCase("before \\aaaa after", "before \\aaaa after", "before  after", "before  after"),
                unknownCommandCase("\\aaaa", "\\aaaa", "", ""),
                unknownCommandCase("\\aaaa{}after", "\\aaaa{}after", "after", "after"),
                unknownCommandCase("before \\aaaa{b{c}d}{ef} after",
                        "before \\aaaa{b{c}d}{ef} after", "before bcdef after", "before  after"),
                unknownCommandCase("\\aaaa{one}{two}{three}", "\\aaaa{one}{two}{three}", "onetwothree", ""),
                unknownCommandCase("before \\aaaa{b} {c} after",
                        "before \\aaaa{b} c after", "before b c after", "before  c after"),
                unknownCommandCase("before {x\\aaaa{b}y} after",
                        "before x\\aaaa{b}y after", "before xby after", "before xy after"),
                unknownCommandCase("before \\aaaa{b\\zzzz{c}d} after",
                        "before \\aaaa{b\\zzzz{c}d} after", "before bcd after", "before  after"),
                unknownCommandCase("before \\aaaa{b}\\zzzz{c} after",
                        "before \\aaaa{b}\\zzzz{c} after", "before bc after", "before  after"),
                unknownCommandCase("\\aaaa{b}\\zzzz{c}", "\\aaaa{b}\\zzzz{c}", "bc", ""),
                unknownCommandCase("before \\aaaa{b\\{c} after",
                        "before \\aaaa{b\\{c} after", "before b{c after", "before  after"),
                unknownCommandCase("before \\aaaa{b\\}c} after",
                        "before \\aaaa{b\\}c} after", "before b}c after", "before  after"),
                unknownCommandCase("before \\aaaa{b\\\\} after",
                        "before \\aaaa{b\\\\} after", "before b\\ after", "before  after"),
                unknownCommandCase("before \\aaaa{b\\{c\\}d}{ef} after",
                        "before \\aaaa{b\\{c\\}d}{ef} after", "before b{c}def after", "before  after"),
                unknownCommandCase("before \\aaaa{\\alpha} after",
                        "before \\aaaa{\\alpha} after", "before α after", "before  after"),
                unknownCommandCase("$x \\aaaa{b} y$", "x \\aaaa{b} y", "x b y", "x  y"),
                unknownCommandCase("$\\aaaa{b}y$", "\\aaaa{b}y", "by", "y"),
                unknownCommandCase("$x\\aaaa{b}$", "x\\aaaa{b}", "xb", "x"),
                unknownCommandCase("$x\\aaaa{b{c}d}{ef}y$", "x\\aaaa{b{c}d}{ef}y", "xbcdefy", "xy"),
                unknownCommandCase("$x\\aaaa{b}\\zzzz{c}y$", "x\\aaaa{b}\\zzzz{c}y", "xbcy", "xy"),
                unknownCommandCase("$x \\aaaa{b c} y$", "x \\aaaa{b c} y", "x b c y", "x  y"),
                unknownCommandCase("$x\\aaaa{b c}y$", "x\\aaaa{b c}y", "xb cy", "xy"),
                unknownCommandCase("$x\\aaaa{b c} y$", "x\\aaaa{b c} y", "xb c y", "x y"),
                unknownCommandCase("$x \\aaaa{b c}y$", "x \\aaaa{b c}y", "x b cy", "x y"))
                .flatMap(cases -> cases);
    }

    private static Stream<Arguments> unknownCommandCase(String input, String kept, String unwrapped, String dropped) {
        return Stream.of(
                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.KEEP_COMMAND, kept),
                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.UNWRAP, unwrapped),
                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.DROP, dropped));
    }

    @ParameterizedTest
    @EnumSource(ConversionOptions.UnknownCommandPolicy.class)
    void unknownCommandPolicyPreservesFollowingMathScript(ConversionOptions.UnknownCommandPolicy policy) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy);
        String base = switch (policy) {
            case KEEP_COMMAND -> "\\aaaa{b}";
            case UNWRAP, UNWRAP_OR_NAME -> "b";
            case DROP -> "";
        };
        assertEquals("x" + base + "² y", LatexConv.toUnicode("$x\\aaaa{b}^2 y$", options));
        assertEquals("x" + base + "<sup>2</sup> y", LatexConv.toHtml("$x\\aaaa{b}^2 y$", options));
    }

    @ParameterizedTest
    @EnumSource(ConversionOptions.UnknownCommandPolicy.class)
    void unknownCommandPolicyPreservesFollowingMathScriptSource(ConversionOptions.UnknownCommandPolicy policy) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy).withConvertScripts(false);
        String base = switch (policy) {
            case KEEP_COMMAND -> "\\aaaa{b}";
            case UNWRAP, UNWRAP_OR_NAME -> "{b}";
            case DROP -> "";
        };
        assertEquals("x" + base + "^2 y", LatexConv.toUnicode("$x\\aaaa{b}^2 y$", options));
        assertEquals("x" + base + "_1 y", LatexConv.toUnicode("$x\\aaaa{b}_1 y$", options));
        assertEquals("x" + base + "_1^2 y", LatexConv.toUnicode("$x\\aaaa{b}_1^2 y$", options));
    }

    @ParameterizedTest
    @MethodSource("unknownCommandScriptOrderCases")
    void unknownCommandPolicyPreservesOtherScript(String input,
                                                  ConversionOptions.UnknownCommandPolicy policy,
                                                  String expectedUnicode,
                                                  String expectedHtml) {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(policy);
        assertEquals(expectedUnicode, LatexConv.toUnicode(input, options));
        assertEquals(expectedHtml, LatexConv.toHtml(input, options));
    }

    private static Stream<Arguments> unknownCommandScriptOrderCases() {
        return Stream.concat(
                Stream.of("$x^{a}_{\\aaaa{b}}$", "$x_{\\aaaa{b}}^{a}$")
                        .flatMap(input -> Stream.of(
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.KEEP_COMMAND,
                                        "x_(\\aaaa{b})ᵃ", "x<sub>\\aaaa{b}</sub><sup>a</sup>"),
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.UNWRAP,
                                        "x_bᵃ", "x<sub>b</sub><sup>a</sup>"),
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.DROP,
                                        "xᵃ", "x<sub></sub><sup>a</sup>"))),
                Stream.of("$x^{\\zzzz{a}}_{\\aaaa{b}}$", "$x_{\\aaaa{b}}^{\\zzzz{a}}$")
                        .flatMap(input -> Stream.of(
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.KEEP_COMMAND,
                                        "x_(\\aaaa{b})^(\\zzzz{a})", "x<sub>\\aaaa{b}</sub><sup>\\zzzz{a}</sup>"),
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.UNWRAP,
                                        "x_bᵃ", "x<sub>b</sub><sup>a</sup>"),
                                Arguments.of(input, ConversionOptions.UnknownCommandPolicy.DROP,
                                        "x", "x<sub></sub><sup></sup>"))));
    }

    @Test
    void mathSpacingFallbackStillRestoresSourceGaps() {
        assertEquals("(R) = 2", LatexConv.toUnicode("$(R) = 2$"));
        assertEquals("x ≥ 2", LatexConv.toUnicode("$x \\ge 2$"));
    }

    @Test
    void pi() {
        // JabRef issue #7291: $\pi$ used to render as literal "pi"
        assertEquals("π", LatexConv.toUnicode("$\\pi$"));
    }
}
