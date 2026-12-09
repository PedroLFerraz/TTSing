package com.pedrolopes.ttsing.data.news.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pedrolopes.ttsing.data.news.YouTube
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Opens a news database as an older version left it, the way the app does, with
 * [NEWS_MIGRATIONS]. Room checks the migrated tables against the entities on open, so a
 * migration that leaves the schema wrong fails here instead of on the phone; there is no
 * destructive fallback, on purpose, so that would be a crash.
 */
@RunWith(RobolectricTestRunner::class)
class NewsMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "news-migration-test.db"
    private var db: NewsDatabase? = null

    @Before
    fun clear() {
        context.deleteDatabase(name)
    }

    @After
    fun close() {
        db?.close()
        context.deleteDatabase(name)
    }

    /** Writes version 5's schema, as Room created it, with a feed and four stories in it. */
    private fun createVersion5() {
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v5 ->
            v5.execSQL("CREATE TABLE IF NOT EXISTS `feeds` (`url` TEXT NOT NULL, `title` TEXT NOT NULL, `siteLink` TEXT, `language` TEXT, `lastRefreshedAt` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `topic` TEXT, `folder` TEXT, PRIMARY KEY(`url`))")
            v5.execSQL("CREATE TABLE IF NOT EXISTS `articles` (`id` TEXT NOT NULL, `feedUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `link` TEXT NOT NULL, `summary` TEXT, `contentHtml` TEXT, `imageUrl` TEXT, `publishedAt` INTEGER NOT NULL, `fetchedAt` INTEGER NOT NULL, `textLength` INTEGER NOT NULL, `blockIndex` INTEGER NOT NULL, `sentenceIndex` INTEGER NOT NULL, `lastOpenedAt` INTEGER NOT NULL, `isRead` INTEGER NOT NULL, `blockCount` INTEGER NOT NULL DEFAULT 0, `fullTextIssue` TEXT, PRIMARY KEY(`id`))")
            v5.execSQL("CREATE INDEX IF NOT EXISTS `index_articles_feedUrl` ON `articles` (`feedUrl`)")
            v5.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            v5.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4abfedc9f13617ed95c743e1a25c1e42')")
            v5.execSQL(
                "INSERT INTO feeds VALUES ('$FEED', 'MBLiveTV', 'https://www.youtube.com/channel/UCx', NULL, 5, 1, NULL, 'Saúde')",
            )
            v5.execSQL(
                """INSERT INTO articles VALUES
                   ('a', '$FEED', 'Análises Renais #1', 'https://www.youtube.com/watch?v=aaaaaaaaaaa', 'desc', NULL, NULL, 200, 300, 0, 0, 0, 400, 1, 0, NULL),
                   ('b', '$FEED', 'Live de sexta', 'https://www.youtube.com/watch?v=bbbbbbbbbbb', NULL, NULL, NULL, 100, 300, 0, 3, 2, 0, 0, 12, NULL),
                   ('c', '$FEED', 'Um corte', 'https://www.youtube.com/shorts/ccccccccccc', NULL, NULL, NULL, 50, 300, 0, 0, 0, 0, 0, 0, NULL),
                   ('d', '$FEED', 'A link to a Short', 'https://example.com/?next=https://www.youtube.com/shorts/ddddddddddd', NULL, NULL, NULL, 10, 300, 0, 0, 0, 0, 0, 0, NULL)""",
            )
            v5.version = 5
        }
    }

    private fun openWithMigrations(): NewsDatabase =
        Room.databaseBuilder(context, NewsDatabase::class.java, name)
            .addMigrations(*NEWS_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { db = it }

    @Test
    fun `version 5 opens with its feeds, stories and reading state intact, nothing hidden`() = runBlocking {
        createVersion5()
        val dao = openWithMigrations().newsDao()

        val feed = dao.feed(FEED)!!
        assertEquals("MBLiveTV", feed.title)
        assertEquals("Saúde", feed.folder)
        assertNull(feed.onlyTitles)
        assertNull(feed.hideTitles)

        assertNull(feed.hiddenKinds)

        assertEquals(listOf("a", "b", "c", "d"), dao.observeArticles(FEED).first().map { it.id })
        val read = dao.article("a")!!
        assertTrue(read.isRead)
        assertEquals(400L, read.lastOpenedAt)
        assertFalse(read.hidden)
        val inProgress = dao.article("b")!!
        assertEquals(3, inProgress.blockIndex)
        assertEquals(2, inProgress.sentenceIndex)
        assertEquals(12, inProgress.blockCount)
        assertFalse(inProgress.hidden)
        assertEquals(7, db!!.openHelper.readableDatabase.version)
    }

    @Test
    fun `stored Shorts are known for Shorts, other uploads wait for a refresh to say`() = runBlocking {
        createVersion5()
        val dao = openWithMigrations().newsDao()
        assertEquals(YouTube.Kind.SHORT, dao.article("c")!!.kind)
        // Only a Short's own link counts, not one that merely mentions it.
        assertNull(dao.article("d")!!.kind)
        assertNull(dao.article("a")!!.kind)
        assertNull(dao.article("b")!!.kind)

        dao.setFilter(FEED, onlyTitles = null, hideTitles = null, hiddenKinds = "SHORT")
        assertEquals(listOf("a", "b", "d"), dao.observeArticles(FEED).first().map { it.id })
    }

    @Test
    fun `a migrated feed takes a filter`() = runBlocking {
        createVersion5()
        val dao = openWithMigrations().newsDao()
        dao.setFilter(FEED, onlyTitles = "Análises Renais", hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("a"), dao.observeArticles(FEED).first().map { it.id })
    }

    private companion object {
        const val FEED = "https://www.youtube.com/feeds/videos.xml?channel_id=UCx"
    }
}
