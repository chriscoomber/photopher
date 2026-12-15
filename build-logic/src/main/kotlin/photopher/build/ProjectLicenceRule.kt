package photopher.build

/** Checks that the repository's `LICENSE` is the MIT licence (the project's own licence). */
object ProjectLicenceRule {
    private val head = "MIT License"
    private val tail = """
        Permission is hereby granted, free of charge, to any person obtaining a copy
        of this software and associated documentation files (the "Software"), to deal
        in the Software without restriction, including without limitation the rights
        to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
        copies of the Software, and to permit persons to whom the Software is
        furnished to do so, subject to the following conditions:

        The above copyright notice and this permission notice shall be included in all
        copies or substantial portions of the Software.

        THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
        IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
        FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
        AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
        LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
        OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
        SOFTWARE.
    """.trimIndent()

    // The copyright line may differ (year range, holder); everything else must match word for word.
    private val pattern = Regex(
        Regex.escape(head) + " " + """Copyright \(c\) \d{4}(-\d{4})? .+?""" + " " + Regex.escape(squash(tail)),
    )

    /** True when [text] is the MIT licence text, whitespace and line breaks aside, with any copyright line. */
    fun isMit(text: String): Boolean = pattern.matches(squash(text))

    private fun squash(text: String): String = text.trim().replace(Regex("\\s+"), " ")
}
