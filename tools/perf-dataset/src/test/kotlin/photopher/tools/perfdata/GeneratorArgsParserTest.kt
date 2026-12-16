package photopher.tools.perfdata

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GeneratorArgsParserTest {
    private fun parse(vararg args: String) = GeneratorArgsParser.parse(arrayOf(*args))

    private fun invalid(vararg args: String) = assertIs<ParsedArgs.Invalid>(parse(*args)).message

    @Test
    fun `the target is required`() {
        assertTrue("--target" in invalid())
        assertTrue("--target" in invalid("--count", "5"))
    }

    @Test
    fun `count and seed have their defaults`() {
        assertEquals(GeneratorArgs(Paths.get("x"), 10_000, 1L, null), assertIs<ParsedArgs.Parsed>(parse("--target", "x")).args)
        assertEquals(GeneratorArgs(Paths.get("x"), 7, -3L, null), assertIs<ParsedArgs.Parsed>(parse("--target", "x", "--count", "7", "--seed", "-3")).args)
    }

    @Test
    fun `a share to mutate must be above 0 and at most 50`() {
        assertEquals(50.0, assertIs<ParsedArgs.Parsed>(parse("--target", "x", "--mutate", "50")).args.mutateSharePercent)
        assertEquals(0.5, assertIs<ParsedArgs.Parsed>(parse("--target", "x", "--mutate", "0.5")).args.mutateSharePercent)
        for (bad in listOf("0", "-1", "50.1", "lots")) assertTrue("--mutate" in invalid("--target", "x", "--mutate", bad), bad)
    }

    @Test
    fun `a count from 1 to 1,000,000 is accepted`() {
        assertEquals(1, assertIs<ParsedArgs.Parsed>(parse("--target", "x", "--count", "1")).args.count)
        assertEquals(1_000_000, assertIs<ParsedArgs.Parsed>(parse("--target", "x", "--count", "1000000")).args.count)
    }

    @Test
    fun `a count of 0 or above 1,000,000 is refused`() {
        for (bad in listOf("0", "1000001", "-5", "many")) assertTrue("--count" in invalid("--target", "x", "--count", bad), bad)
    }

    @Test
    fun `an unknown flag is refused and named`() {
        assertTrue("--colour" in invalid("--target", "x", "--colour", "red"))
        assertTrue("--seed" in invalid("--target", "x", "--seed"))
    }
}
