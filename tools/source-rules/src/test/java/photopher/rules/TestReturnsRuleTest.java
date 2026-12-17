package photopher.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The skipped-test rule on made-up Kotlin and Java test files in a temp folder. */
class TestReturnsRuleTest {
    @TempDir
    Path temp;

    private List<String> problemsIn(String fileName, String source) throws IOException {
        Path file = temp.resolve(fileName);
        Files.writeString(file, source);
        return TestReturnsRule.findProblems(temp, file);
    }

    private List<String> kotlin(String declaration) throws IOException {
        return problemsIn("ExampleTest.kt", "class ExampleTest {\n    @Test\n    " + declaration + "\n}\n");
    }

    @Test
    @DisplayName("allows a Kotlin test with a block body")
    void allowsAKotlinTestWithABlockBody() throws IOException {
        assertEquals(List.of(), kotlin("fun `does a thing`() {\n        assertEquals(1, 1)\n    }"));
        assertEquals(List.of(), kotlin("fun `does a thing`(@TempDir dir: Path) {\n    }"));
        assertEquals(List.of(), kotlin("fun `does a thing`(): Unit {\n    }"));
    }

    @Test
    @DisplayName("allows the Unit expression bodies")
    void allowsTheUnitExpressionBodies() throws IOException {
        assertEquals(List.of(), kotlin("fun `a`() = runTest {\n        compute()\n    }"));
        assertEquals(List.of(), kotlin("fun `a`() = runBlocking<Unit> {\n        compute()\n    }"));
        assertEquals(List.of(), kotlin("fun `a`(): Unit = compute()"));
        assertEquals(List.of(), kotlin("fun `a`(): Unit =\n        compute()"));
    }

    @Test
    @DisplayName("flags a bare runBlocking expression body, whose type is the value of its last line")
    void flagsABareRunBlockingExpressionBody() throws IOException {
        assertEquals(1, kotlin("fun `a`() = runBlocking {\n        compute()\n    }").size());
    }

    @Test
    @DisplayName("flags other expression bodies")
    void flagsOtherExpressionBodies() throws IOException {
        assertEquals(1, kotlin("fun `a`() = assertFailsWith<IllegalStateException> { compute() }").size());
        assertEquals(1, kotlin("fun `a`() =\n        assertThrows<IOException> { compute() }").size());
        assertEquals(1, kotlin("fun `a`() = withTimeout(5) { compute() }").size());
    }

    @Test
    @DisplayName("flags a declared return type that is not Unit")
    void flagsADeclaredReturnTypeThatIsNotUnit() throws IOException {
        assertEquals(1, kotlin("fun `a`(): Boolean {\n        return true\n    }").size());
        assertEquals(1, kotlin("fun `a`(): String = runTest { \"x\" }").size());
    }

    @Test
    @DisplayName("looks past other annotations between the test annotation and the function")
    void looksPastOtherAnnotationsBetweenTheTestAnnotationAndTheFunction() throws IOException {
        String source = "@Test\n@Tag(\"slow\")\nfun `a`() = compute()\n";
        assertEquals(1, problemsIn("ExampleTest.kt", source).size());
    }

    @Test
    @DisplayName("ignores functions that are not tests")
    void ignoresFunctionsThatAreNotTests() throws IOException {
        assertEquals(List.of(), problemsIn("Helper.kt", "fun helper() = compute()\nprivate fun other(): Int = 1\n"));
    }

    @Test
    @DisplayName("reports the test's name and line")
    void reportsTheTestsNameAndLine() throws IOException {
        List<String> found = kotlin("fun `a thing`() = compute()");
        assertEquals(1, found.size());
        assertTrue(found.get(0).startsWith("ExampleTest.kt:3: `a thing` "), found.get(0));
    }

    @Test
    @DisplayName("allows a Java test that returns void and flags one that returns anything else")
    void allowsAJavaTestThatReturnsVoidAndFlagsOneThatReturnsAnythingElse() throws IOException {
        String ok = "class A {\n    @Test\n    @DisplayName(\"x\")\n    void works() throws IOException {\n    }\n}\n";
        assertEquals(List.of(), problemsIn("A.java", ok));
        String bad = "class A {\n    @Test\n    @DisplayName(\"x\")\n    public boolean works() {\n        return true;\n    }\n}\n";
        List<String> found = problemsIn("A.java", bad);
        assertEquals(1, found.size());
        assertTrue(found.get(0).contains("works returns boolean instead of void"), found.get(0));
    }

    @Test
    @DisplayName("is in scope for Kotlin and Java in test source sets, not in shipped main sets")
    void isInScopeForKotlinAndJavaInTestSourceSetsNotInShippedMainSets() {
        assertTrue(TestReturnsRule.inScope(Path.of("core/src/test/kotlin/photopher/core/ExampleTest.kt")));
        assertTrue(TestReturnsRule.inScope(Path.of("data/src/integrationTest/kotlin/photopher/data/ExampleTest.kt")));
        assertTrue(TestReturnsRule.inScope(Path.of("tools/source-rules/src/test/java/photopher/rules/ExampleTest.java")));
        assertTrue(TestReturnsRule.inScope(Path.of("build-logic/src/test/kotlin/photopher/build/ExampleTest.kt")));
        assertFalse(TestReturnsRule.inScope(Path.of("core/src/main/kotlin/photopher/core/Example.kt")));
        assertFalse(TestReturnsRule.inScope(Path.of("core/src/test/resources/example.json")));
        assertFalse(TestReturnsRule.inScope(Path.of("core/build.gradle.kts")));
    }
}
