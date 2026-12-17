package dev.pambudi.imud.engine

import dev.pambudi.imud.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrollParseTest {
    @Test
    fun kindAndCursorFromTheSitesOwnRequest() {
        val url = "/api/v1/friendships/1752429387/followers/?count=12&max_id=QVFE%3D%3D&search_surface=follow_list_page"
        assertEquals("followers", WebScroller.kindOf(url))
        assertEquals("1752429387", WebScroller.idOf(url))
        assertEquals("QVFE==", WebScroller.maxIdOf(url))
        assertEquals("following", WebScroller.kindOf("https://www.instagram.com/api/v1/friendships/5/following/?count=12"))
        assertNull(WebScroller.maxIdOf("/api/v1/friendships/5/following/?count=12"))
        assertNull(WebScroller.kindOf("/api/v1/users/web_profile_info/?username=x"))
    }

    @Test
    fun friendshipsPage() {
        val body = """{"users":[{"pk":"11","username":"a","full_name":"A","is_verified":true},{"pk_id":"12","username":"b"},{"username":"nopk"}],"next_max_id":"24","status":"ok"}"""
        val page = WebScroller.parseFriendships(body)!!
        assertEquals(listOf("11", "12"), page.users.map { it.id })
        assertEquals("24", page.next)
        assertEquals(true, page.users[0].verified)
        assertNull(WebScroller.parseFriendships("""{"users":[],"next_max_id":null}""")!!.next)
        assertNull(WebScroller.parseFriendships("<html>"))
    }

    @Test
    fun graphqlEdges() {
        val body = """{"data":{"user":{"edge_followed_by":{"count":2,"edges":[{"node":{"id":"1","username":"x"}},{"node":{"id":"2","username":"y"}}]},
            "edge_follow":{"count":1,"edges":[{"node":{"id":"3","username":"z"}}]},"edge_mutual":{"count":0}}}}"""
        val got = WebScroller.parseGraphql(body)
        assertEquals(listOf("x", "y"), got["followers"]?.map { it.username })
        assertEquals(listOf("z"), got["following"]?.map { it.username })
        assertEquals(emptyMap<String, Any>(), WebScroller.parseGraphql("""{"data":{"user":{"edge_followed_by":{"count":682}}}}"""))
    }

    @Test
    fun appEngineUsesBigPagesAndTheJsonProfile() {
        val cfg = FetchConfig.from(Settings(fetchEngine = "app", pageSize = 12, profileSource = "html"))
        assertEquals("app", cfg.engine)
        assertEquals(FetchConfig.APP_PAGE_SIZE, cfg.pageSize)
        assertEquals("api", cfg.profileSource)
        assertEquals("webview", FetchConfig.from(Settings(fetchEngine = "bogus")).engine)
    }
}
