package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupTile
import photopher.ui.kit.GroupTileView
import photopher.ui.kit.GroupTileWords
import photopher.ui.kit.TileFlow
import photopher.ui.kit.tileFlowHeight
import photopher.ui.theme.PhotopherTheme
import kotlin.test.assertEquals

/** The worked-out height of a block of group tiles against the height the tiles take when nothing holds them to one. */
@OptIn(ExperimentalTestApi::class)
class TileFlowHeightUiTest {
    private val names = listOf(
        "Dogs", "Christmas at Grandma's house with everybody there", "2019", "Averyveryverylongnamewithnospacesinitatallanywhere",
        "Été à la plage, Côte d'Azur", "写真と家族の思い出のアルバム二千十九年", "صور العائلة في الصيف", "Party 🎉🎂 at home", "gjpqy", "Holidays in Cornwall, Devon and the Isle of Wight with the caravan",
    )

    /** Each name with a long and a short count, the last with a count that wraps. */
    private fun words(tiles: Int) = List(tiles) { index ->
        val count = if (index % 4 == 3) "1,234,567" else "${index + 1}"
        GroupTileWords(names[index % names.size], listOf("$count photos so far", "$count of $count selected"))
    }

    @ParameterizedTest
    @ValueSource(floats = [1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f])
    fun `the worked-out height is the height the tiles take`(scale: Float) {
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(2_800, 1_000) {
            var tiles by mutableStateOf(words(1))
            var width by mutableStateOf(0)
            var worked = 0
            var taken = 0
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    PhotopherTheme(appearance) {
                        worked = tileFlowHeight(tiles, width)
                        Box(Modifier.requiredWidth(with(LocalDensity.current) { width.toDp() }).wrapContentHeight(unbounded = true).onSizeChanged { taken = it.height }) {
                            TileFlow(tiles) { tile ->
                                GroupTileView(GroupTile(GroupKey.Year(1), tile.name, 1, emptyList(), place = null), tile.counts[0], tile.counts[1], hoverText = null, onOpen = {}) {}
                            }
                        }
                    }
                }
            }
            for (count in listOf(1, 3, 10, 23)) {
                // Around the widths where one more tile fits in a row, and some between them.
                val step = with(Density(scale)) { 196 * density }
                for (columns in 1..6) for (off in listOf(-17, -16, -15, 0, 60)) {
                    tiles = words(count)
                    width = (step * columns).toInt() + off
                    waitForIdle()
                    assertEquals(taken, worked, "$name at $scale: $count tiles, $width wide")
                }
            }
        }
    }
}
