package photopher.build

import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LicenceRulesTest {
    private val allowed = setOf("MIT", "Apache-2.0", "BSD-3-Clause")
    private val normalizer = mapOf(
        "The Apache Software License, Version 2.0" to "Apache-2.0",
        "https://www.apache.org/licenses/LICENSE-2.0.txt" to "Apache-2.0",
        "GNU General Public License v3" to "GPL-3.0-only",
        "The MIT License" to "MIT",
    )

    private fun dependency(module: String, names: List<String>, urls: List<String> = emptyList()) =
        ReportedDependency(module, "1.0", names, urls)

    @Test
    fun `fails a dependency with no licence`() {
        val lines = DependencyLicenceRule.violations(listOf(dependency("a:b", emptyList())), normalizer, allowed)
        assertEquals(1, lines.size)
        assertContains(lines.single(), "a:b")
        assertContains(lines.single(), "no licence")
    }

    @Test
    fun `fails a licence outside the allowed list`() {
        val lines = DependencyLicenceRule.violations(
            listOf(dependency("c:d", listOf("GNU General Public License v3"))), normalizer, allowed,
        )
        assertContains(lines.single(), "c:d")
    }

    @Test
    fun `normalises POM names and URLs to SPDX`() {
        val byName = dependency("e:f", listOf("The Apache Software License, Version 2.0"))
        val byUrl = dependency("g:h", listOf("Unknown name"), listOf("https://www.apache.org/licenses/LICENSE-2.0.txt"))
        val byHttpUrl = dependency("i:j", emptyList(), listOf("http://www.apache.org/licenses/LICENSE-2.0.txt"))
        assertEquals(emptyList(), DependencyLicenceRule.violations(listOf(byName, byUrl, byHttpUrl), normalizer, allowed))
    }

    @Test
    fun `passes a dual licence when one is allowed`() {
        val dual = dependency("k:l", listOf("GNU General Public License v3", "The MIT License"))
        assertEquals(emptyList(), DependencyLicenceRule.violations(listOf(dual), normalizer, allowed))
    }

    private fun part(path: String, licence: String = "MIT", editions: Set<String> = setOf("standard", "ai"), sha: String? = null) =
        BundledPart(path, editions, "name", null, licence, "source", sha)

    @Test
    fun `a curated part with a licence outside the allowed list fails`() {
        val parts = listOf(part("natives/a.dll", "GPL-3.0-only"), part("natives/b.dll"), part("natives/c.dll", "GPL-3.0-only", setOf("ai")))
        val bad = BundledPartsRules.disallowed(parts, "standard", allowed)
        assertEquals(listOf("natives/a.dll"), bad.map { it.path })
    }

    @Test
    fun `a bundled file missing from the curated list fails`() {
        val parts = listOf(part("natives/a.dll"), part("models/m.onnx", editions = setOf("ai")))
        val unlisted = BundledPartsRules.unlisted(parts, "standard", setOf("natives/a.dll", "natives/x.dll", "models/m.onnx"))
        assertEquals(setOf("natives/x.dll", "models/m.onnx"), unlisted)
    }

    @Test
    fun `a curated checksum that does not match fails`() {
        val parts = listOf(part("natives/a.dll").copy(sha256 = "AA11"), part("natives/b.dll").copy(sha256 = "bb22"), part("natives/c.dll"))
        val problems = BundledPartsRules.checksumProblems(parts, "standard", mapOf("natives/a.dll" to "aa11", "natives/b.dll" to "ff00"))
        assertEquals(listOf("natives/b.dll does not match its curated checksum."), problems)
    }

    @Test
    fun `a checksummed file that is not bundled fails`() {
        val parts = listOf(part("natives/a.dll").copy(sha256 = "aa11"), part("natives/x.dll", editions = setOf("ai")).copy(sha256 = "cc"))
        val problems = BundledPartsRules.checksumProblems(parts, "standard", emptyMap())
        assertEquals(listOf("natives/a.dll has a checksum but the file is not bundled."), problems)
    }

    @Test
    fun `the native file set passes when the names match exactly`() {
        assertTrue(NativeFileSet.compare(setOf("a.dll", "b.dll"), setOf("b.dll", "a.dll")).matches)
        assertFalse(NativeFileSet.compare(setOf("a.dll"), setOf("A.DLL")).matches)
    }

    @Test
    fun `the native file set lists missing files`() {
        val difference = NativeFileSet.compare(setOf("a.dll", "b.dll"), setOf("a.dll"))
        assertEquals(setOf("b.dll"), difference.missing)
        assertTrue(difference.extra.isEmpty())
    }

    @Test
    fun `the native file set lists extra files`() {
        val difference = NativeFileSet.compare(setOf("a.dll"), setOf("a.dll", "sharpyuv.dll"))
        assertEquals(setOf("sharpyuv.dll"), difference.extra)
        assertTrue(difference.missing.isEmpty())
    }

    private val standardBundled = setOf(
        "windows/natives/sqlitejdbc.dll", "windows/natives/heif.dll", "windows/natives/libde265.dll",
        "common/licences/THIRD-PARTY-NOTICES.txt",
    )

    @Test
    fun `the edition check fails on the ai project`() {
        val lines = EditionContentsRule.violations(setOf(":core", ":ai"), emptySet(), emptySet(), standardBundled)
        assertContains(lines.single(), ":ai")
    }

    @Test
    fun `the edition check fails on an ONNX Runtime artifact`() {
        val lines = EditionContentsRule.violations(emptySet(), setOf("org.jetbrains", "com.microsoft.onnxruntime"), emptySet(), standardBundled)
        assertContains(lines.single(), "com.microsoft.onnxruntime")
    }

    @Test
    fun `the edition check fails on a model file in the bundled files`() {
        val lines = EditionContentsRule.violations(emptySet(), emptySet(), setOf("x.onnx"), standardBundled + "common/models/clip.onnx")
        assertTrue(lines.any { "x.onnx" in it })
        assertTrue(lines.any { "common/models/clip.onnx" in it })
        val runtime = EditionContentsRule.violations(emptySet(), emptySet(), emptySet(), standardBundled + "windows/natives/onnxruntime.dll")
        assertContains(runtime.single(), "onnxruntime.dll")
    }

    @Test
    fun `the edition check passes for the standard edition's parts`() {
        assertEquals(emptyList(), EditionContentsRule.violations(setOf(":core", ":data"), setOf("org.xerial"), setOf("a.jar"), standardBundled))
    }

    private val mit = """
        MIT License

        Copyright (c) 2026 The Photopher authors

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

    @Test
    fun `accepts the MIT licence with any copyright line`() {
        assertTrue(ProjectLicenceRule.isMit(mit))
        assertTrue(ProjectLicenceRule.isMit(mit.replace("2026 The Photopher authors", "2019-2024 Somebody Else")))
        assertTrue(ProjectLicenceRule.isMit(mit.replace("\n", "\r\n")))
    }

    @Test
    fun `rejects another licence`() {
        assertFalse(ProjectLicenceRule.isMit("GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007"))
        assertFalse(ProjectLicenceRule.isMit(""))
    }

    @Test
    fun `rejects an altered MIT text`() {
        assertFalse(ProjectLicenceRule.isMit(mit.replace("free of charge", "for a fee")))
        assertFalse(ProjectLicenceRule.isMit(mit.replace("Copyright (c) 2026 The Photopher authors", "")))
    }

    @Test
    fun `the cache key changes when a manifest changes`() {
        val manifest = """{"name": "native"}""".toByteArray()
        val triplet = "set(VCPKG_CRT_LINKAGE static)".toByteArray()
        val key = CacheKey.of(listOf(manifest, triplet))
        assertEquals(16, key.length)
        assertEquals(key, CacheKey.of(listOf(manifest, triplet)))
        assertFalse(key == CacheKey.of(listOf("""{"name": "native2"}""".toByteArray(), triplet)))
    }
}
