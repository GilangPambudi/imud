package dev.pambudi.imud.engine

import android.content.ContentValues
import android.content.Context
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Status
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

/**
 * Where a scroll run stands.
 * mode: "web" (Instagram's site scrolled inside imud) or "app" (the Instagram app scrolled through Accessibility).
 * phase: profile, open, followers, following, cooldown, saving, done, failed.
 */
data class ScrollState(
    val mode: String,
    val target: String,
    val phase: String,
    val followers: Int = 0,
    val followersTotal: Int = 0,
    val following: Int = 0,
    val followingTotal: Int = 0,
    val scrolls: Int = 0,
    val note: String = "",
    val snapshotId: Long = 0,
) {
    val running: Boolean get() = phase != "done" && phase != "failed"
}

/**
 * Collects what a scroll run sees and saves it as an ordinary snapshot (source scroll_web or scroll_app),
 * so History, Result and the comparisons work on it as on any other snapshot.
 */
object ScrollCapture {
    const val TAG = "scroll"
    private val _state = MutableStateFlow<ScrollState?>(null)
    val state: StateFlow<ScrollState?> = _state.asStateFlow()

    private val io = Executors.newSingleThreadExecutor()
    private val lists = mapOf("followers" to LinkedHashMap<String, IgUser>(), "following" to LinkedHashMap<String, IgUser>())
    private var profile: IgProfile? = null
    @Volatile var stopRequested = false
        private set

    val running: Boolean get() = _state.value?.running == true

    fun begin(mode: String, target: String) {
        synchronized(this) {
            lists.values.forEach { it.clear() }
            profile = null
            stopRequested = false
            _state.value = ScrollState(mode = mode, target = target, phase = "profile")
        }
        AppLog.i(TAG, "start mode=$mode target=@$target")
    }

    fun setProfile(p: IgProfile) {
        profile = p
        update { it.copy(followersTotal = p.followers, followingTotal = p.following) }
    }

    fun phase(phase: String, note: String = "") = update { it.copy(phase = phase, note = note) }

    fun scrolled() = update { it.copy(scrolls = it.scrolls + 1) }

    fun requestStop() {
        if (!running) return
        stopRequested = true
        AppLog.i(TAG, "stop asked by the user")
    }

    fun count(kind: String): Int = synchronized(this) { lists.getValue(kind).size }

    /** Adds accounts to a list and returns how many were new. */
    fun add(kind: String, users: List<IgUser>): Int {
        val fresh = synchronized(this) {
            val map = lists.getValue(kind)
            users.count { u -> u.id.isNotBlank() && map.putIfAbsent(u.id, u) == null }
        }
        if (fresh > 0) update { if (kind == "followers") it.copy(followers = count(kind)) else it.copy(following = count(kind)) }
        return fresh
    }

    fun fail(note: String) {
        AppLog.e(TAG, "failed: $note")
        update { it.copy(phase = "failed", note = note) }
    }

    /**
     * Saves what was seen, even a part of it; nothing is saved when both lists are empty.
     * Calls [onSaved] with the snapshot id (0 when nothing was saved).
     */
    fun finish(context: Context, note: String = "", onSaved: (Long) -> Unit = {}) {
        val cur = _state.value ?: return
        if (!cur.running) return
        update { it.copy(phase = "saving", note = note) }
        val followers: List<IgUser>
        val following: List<IgUser>
        synchronized(this) {
            followers = lists.getValue("followers").values.toList()
            following = lists.getValue("following").values.toList()
        }
        val p = profile
        val app = context.applicationContext
        io.execute {
            val id = runCatching { save(app, cur, p, followers, following) }
                .onFailure { AppLog.e(TAG, "saving failed", it) }
                .getOrDefault(0L)
            update { it.copy(phase = if (id > 0) "done" else "failed", snapshotId = id, note = if (id > 0) note else "nothing to save") }
            onSaved(id)
        }
    }

    private fun save(context: Context, st: ScrollState, p: IgProfile?, followers: List<IgUser>, following: List<IgUser>): Long {
        if (followers.isEmpty() && following.isEmpty()) {
            AppLog.w(TAG, "nothing seen, no snapshot saved")
            return 0L
        }
        val owner = Session.userId().orEmpty()
        val id = Db.create(owner, p?.userId.orEmpty(), p?.username ?: st.target, source = "scroll_${st.mode}")
        Db.addUsers(id, "followers", followers, 0)
        Db.addUsers(id, "following", following, 0)
        val fTotal = p?.followers ?: 0
        val gTotal = p?.following ?: 0
        val complete = p != null && IgEngine.isComplete(followers.size, fTotal) && IgEngine.isComplete(following.size, gTotal)
        Db.update(
            id,
            ContentValues().apply {
                if (p != null) {
                    put("target_full_name", p.fullName)
                    put("target_pic", p.picUrl)
                    put("target_verified", p.isVerified)
                    put("followers_count", p.followers)
                    put("following_count", p.following)
                }
                put("fetched_followers", followers.size)
                put("fetched_following", following.size)
                put("status", Status.DONE)
                put("complete", complete)
                put("phase", "")
            },
        )
        val made = (followers + following).count { it.id.startsWith(Db.USERNAME_ID_PREFIX) }
        AppLog.i(
            TAG,
            "saved snap#$id (scroll_${st.mode}): followers ${followers.size}/$fTotal, following ${following.size}/$gTotal, " +
                "complete=$complete, scrolls=${st.scrolls}" + if (made > 0) ", $made accounts known only by username" else "",
        )
        Prefs.lastSnapshotAt = System.currentTimeMillis()
        Notifier.afterSnapshot(context, id)
        return id
    }

    private fun update(block: (ScrollState) -> ScrollState) {
        synchronized(this) { _state.value = _state.value?.let(block) }
    }

    fun clear() {
        if (!running) _state.value = null
    }
}
