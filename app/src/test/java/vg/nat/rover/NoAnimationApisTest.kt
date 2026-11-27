package vg.nat.rover

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class NoAnimationApisTest {
    @Test fun appCodeDoesNotUseComposeAnimationApis() {
        val source = File("src/main")
        assertTrue("source directory is missing", source.isDirectory)
        val banned = Regex("\\b(?:AnimatedVisibility|AnimatedContent|Crossfade|animate\\w*AsState|Animatable|updateTransition|rememberInfiniteTransition|animateItem|HorizontalPager|VerticalPager)\\b")
        val violations = source.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }
            .flatMap { file -> file.readLines().mapIndexedNotNull { index, line ->
                if (banned.containsMatchIn(line)) "${file.path}:${index + 1}: $line" else null
            }.asSequence() }.toList()
        assertTrue("animation APIs found:\n${violations.joinToString("\n")}", violations.isEmpty())
    }
}
