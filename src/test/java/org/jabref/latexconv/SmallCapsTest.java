package org.jabref.latexconv;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NullMarked
class SmallCapsTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "\\textsc{L{\\'o}pez}",
            "\\textsc {L{\\'o}pez}",
            "{\\sc L{\\'o}pez}",
            "{\\scshape L{\\'o}pez}"
    })
    void htmlPreservesSmallCapsAroundAccentedText(String input) {
        assertEquals("<span style=\"font-variant: small-caps\">López</span>", LatexConv.toHtml(input));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            \\textsc{Outer \\textsc{inner} text} | Outer inner text
            {\\sc Outer {\\sc inner} text} | Outer inner text
            {\\scshape Outer {\\scshape inner} text} | Outer inner text
            \\textsc{A \\& <B>} | A &amp; &lt;B&gt;
            \\textsc{A\\{B\\}C} | A{B}C
            """)
    void htmlKeepsNestedSmallCapsAndEscapesContent(String input, String expectedContent) {
        assertEquals("<span style=\"font-variant: small-caps\">" + expectedContent + "</span>", LatexConv.toHtml(input));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\textsc{inner}", "{\\sc inner}", "{\\scshape inner}"})
    void htmlSmallCapsDoNotLeakOutsideTheirGroup(String input) {
        assertEquals("Before <span style=\"font-variant: small-caps\">inner</span> after", LatexConv.toHtml("Before " + input + " after"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            \\'{\\textsc{a}} | á
            \\={\\textsc{a}} | ā
            $\\acute{\\textsc{a}}$ | á
            $\\mathbb{\\textsc{A}}$ | 𝔸
            $\\mathbf{\\textsc{A}}$ | A
            """)
    void accentsAndMathAlphabetsTransformTextInsteadOfTags(String input, String expectedText) {
        assertEquals("<span style=\"font-variant: small-caps\">" + expectedText + "</span>", LatexConv.toHtml(input));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            $\\acute{}$ | ́
            $\\bar{}$ | ̄
            """)
    void accentsWithEmptyOperandsKeepTheirCombiningMark(String input, String expected) {
        assertEquals(expected, LatexConv.toHtml(input));
    }

    @Test
    void accentKeepsItsCombiningMarkWhenUnknownOperandIsDropped() {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.DROP);
        assertEquals("\u0301", LatexConv.toHtml("\\'{\\unknown{x}}", options));
    }

    @Test
    void accentKeepsItsCombiningMarkWhenSmallCapsOperandIsDropped() {
        ConversionOptions options = ConversionOptions.defaults().withUnknownCommandPolicy(ConversionOptions.UnknownCommandPolicy.DROP);
        assertEquals("<span style=\"font-variant: small-caps\"></span>\u0301", LatexConv.toHtml("\\'{\\textsc{\\unknown{x}}}", options));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\\textsc{L{\\'o}pez}",
            "{\\sc L{\\'o}pez}",
            "{\\scshape L{\\'o}pez}"
    })
    void unicodeSmallCapsKeepOriginalLetterCase(String input) {
        assertEquals("López", LatexConv.toUnicode(input));
    }
}
