package org.jabref.latexconv;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NullMarked
class BibliographyFieldTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            \\(\\Sigma\\Delta\\) | ΣΔ
            {\\(\\Sigma\\)}{\\(\\Delta\\)} | ΣΔ
            {{$\\Sigma$}}{{$\\Delta$}} | ΣΔ
            Linear programming design of semi-digital {FIR} filter and {\\(\\Sigma\\)}{\\(\\Delta\\)} modulator for {VDSL2} transmitter | Linear programming design of semi-digital FIR filter and ΣΔ modulator for VDSL2 transmitter
            {\\O}ie, Gunvor | Øie, Gunvor
            Readable text before \\aaaa and after | Readable text before \\aaaa and after
            Readable text before \\aaaa{bbbb} and after | Readable text before \\aaaa{bbbb} and after
            Readable text before \\aaaa{} and after | Readable text before \\aaaa{} and after
            """)
    void bibliographyFieldsRemainReadableInUnicodeAndHtml(String input, String expected) {
        assertEquals(expected, LatexConv.toUnicode(input));
        assertEquals(expected, LatexConv.toHtml(input));
    }
}
