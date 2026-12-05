package io.github.soclear.oneuix.hook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GosCategoryBatchTest {
    class CategoryResponse(val pkgName: String, val pkgType: String)

    @Test
    fun mixedRefreshPreservesOnlyExplicitGamesWithConflictingCategories() {
        val batch = GosCategoryBatch(CategoryResponse::class.java)
        val conflict = CategoryResponse("selected", "non-game")
        val other = CategoryResponse("other", "non-game")
        val alreadyGame = CategoryResponse("anotherSelection", "game")
        val performancePolicy = Any()
        val replies = listOf(conflict, other, alreadyGame, performancePolicy, null)

        val merged = batch.preserveGames(replies, setOf("selected", "anotherSelection"))
        val selected = merged.first() as CategoryResponse
        assertEquals("selected", selected.pkgName)
        assertEquals("game", selected.pkgType)
        assertEquals("non-game", conflict.pkgType)
        for (i in 1 until replies.size) assertSame(replies[i], merged[i])

        // Removing a user hint must take effect on the next refresh.
        assertSame(conflict, batch.preserveGames(replies, setOf("anotherSelection")).first())
        assertSame(replies, batch.preserveGames(replies, emptySet()))
    }
}
