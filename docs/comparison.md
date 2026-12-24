# Comparison with other converters

How latex-conv relates to two other projects that convert LaTeX, as of 2026-12-24 (each project's `main` branch, latex-conv 0.1.0).

## BibTeXKit's `LaTeXConverter.swift`

[`LaTeXConverter.swift`](https://github.com/ezefranca/BibTeXKit/blob/main/Sources/BibTeXKit/Parsing/LaTeXConverter.swift) is the LaTeX ↔ Unicode converter of the Swift library BibTeXKit (MIT). It has the same purpose as latex-conv — making BibTeX field values readable — and a much smaller scope.

| | BibTeXKit `LaTeXConverter` | latex-conv |
|---|---|---|
| Platform | Swift | Java 24+ (JPMS module) |
| Approach | Single-pass character scanner, about 670 lines including its data | SnuggleTeX parser plus a generated table |
| Character data | About 260 hand-written mappings: 13 accents on selected base letters (135 combinations) and 123 named commands | About 2000 rows merged from Biber, latex2unicode and JabRef |
| Accents without a precomposed character | Left as LaTeX | Combining characters |
| Math mode | None: `$` is copied through, so `$\pi$` becomes `$π$` | `$...$` is parsed: `$\pi$` → `π`, `$\frac{1}{2}$` → `½`, `$x_i^2$` → `xᵢ²`, or passed through untouched on request |
| Formatting commands (`\emph`, `\textbf`, `\textsuperscript`, …) | Kept as unknown commands | Converted to Unicode math alphabets and script characters, or to HTML |
| HTML output | No | Yes |
| Unknown commands | Kept, including their argument | Kept, unwrapped or dropped (configurable) |
| Grouping braces | Removed around zero or one character, kept otherwise (`{DNA}` stays `{DNA}`); an internal mode keeps all of them for BibTeX capitalization protection | Always removed (`{DNA}` → `DNA`) |
| Unicode → LaTeX | Reverse of the same mappings; text commands only (`α` → `\alpha`, `ü` → `\"u`); escapes `& % $ # _ { }` | Table-driven; math symbols get wrapped (`α` → `$\alpha$`), commands get a brace group (`ü` → `{\"{u}}`); script runs become `\textsuperscript{...}`; `%` and `$` are left as they are |
| Failure behavior | Never throws | Never throws |

### Behavior on BibTeXKit's own mappings

Every mapping of `LaTeXConverter.swift` was run through `LatexConv.toUnicode`, in two spellings each (`\'{e}` and `\'e`, `\alpha{}` and `$\alpha$`): 529 inputs, 494 identical results. The differences:

| Input | BibTeXKit | latex-conv | Assessment |
|---|---|---|---|
| `\textasciitilde`, `\textasciicircum`, `\textasciigrave` | `~`, `^`, `` ` `` | kept as command | gap in latex-conv |
| `\SS`, `\yen`, `\degree`, `\land`, `\lor` | `SS`, `¥`, `°`, `∧`, `∨` | kept as command | gap in latex-conv (`\textyen`, `\textdegree`, `\wedge`, `\vee` work) |
| ``` ``a'' ``` | `“a”` | ``` ``a'' ``` | gap in latex-conv: quote ligatures are not converted, dash ligatures are |
| `\AA rhus` | `Århus` | `Å rhus` | gap in latex-conv: TeX swallows the space after a control word (`\AA{}rhus` and `{\AA}rhus` work) |
| `\mu` / `\textmu` | `μ` U+03BC / `µ` U+00B5 | `µ` U+00B5 / `μ` U+03BC | latex-conv has the two swapped |
| `\epsilon` | `ε` U+03B5 | `∊` U+220A | latex-conv follows SnuggleTeX here; `\varepsilon` gives `ε` |
| `\cdot`, `\bullet` | `·` U+00B7, `•` U+2022 | `⋅` U+22C5, `∙` U+2219 | latex-conv uses the math operators, BibTeXKit the text characters |
| `\textquoteleft`, `\textquoteright` | `'` U+0027 | `‘`, `’` | latex-conv is right |
| `{DNA}` | `{DNA}` | `DNA` | intentional on both sides, see table above |

Two details of BibTeXKit's reverse direction are worth noting: it appends `{}` after a generated control word that is followed by a letter (`ßa` → `\ss{}a`), and it separates `--` and `''` with `{}` so that literal characters are not read back as ligatures. latex-conv solves the first by bracing every command; it has no counterpart for the second, and `–` is written as `--`.

### Conclusion

latex-conv covers what `LaTeXConverter.swift` does and goes well beyond it. There is no data to import: the mapping list is a small subset of the conversion table. The comparison did surface the gaps marked above, which are candidates for separate fixes.

## Plurimath

[Plurimath](https://github.com/plurimath/plurimath) (Ruby, BSD-2-Clause) converts between math representation languages: MathML, AsciiMath, UnicodeMath, OMML, OpenMath and LaTeX math. It parses a formula into a common object model and serializes that model into any of the other languages; it also formats numbers per locale and handles UnitsML.

| | Plurimath | latex-conv |
|---|---|---|
| Input | One math formula | A bibliographic field: prose with accents, formatting commands and occasional `$...$` spans |
| LaTeX text mode (`\"{a}`, `\emph`, `\textsuperscript`, biblatex commands) | Out of scope | Core use case |
| LaTeX math coverage | Full formulas: fractions, roots, matrices, limits, delimiters | Symbols, math alphabets, super-/subscripts, fractions that exist as a Unicode character (`½`); other constructs are kept as LaTeX (`\frac{a}{b}`, `\sqrt{2}`) or flattened |
| Output | MathML, AsciiMath, UnicodeMath, OMML, LaTeX | Unicode plain text, minimal HTML (`<i>`, `<b>`, `<sup>`, `<sub>`, …) |
| Reverse direction | Any supported language → LaTeX math | Unicode text → LaTeX |
| Invalid input | Parse error | Never throws; input comes back NFC-normalized |
| Platform | Ruby gem and CLI | Java library |

The closest overlap is Plurimath's UnicodeMath output. UnicodeMath is a linear *notation* that a math renderer builds up again (`\frac{a}{b}` becomes `a/b`, with operators and parentheses carrying structure), whereas latex-conv produces text meant to be read as is and searched (`$\frac{1}{2}$` → `½`, `$x_i$` → `xᵢ`).

### Conclusion

The two do not compete. Plurimath is not usable from the JVM without a Ruby runtime, and it does not handle the text-mode LaTeX that makes up nearly all of a bibliography. It would be the reference to look at if latex-conv ever needs real formula output — MathML for accessible HTML, or OMML for Word export — instead of the current best-effort Unicode rendering; until then, `MathMode.PASSTHROUGH` hands math spans to a dedicated renderer.
