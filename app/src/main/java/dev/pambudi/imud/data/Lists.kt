package dev.pambudi.imud.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Excluded(
    val id: String,
    val username: String,
    val fullName: String,
    val pic: String,
    val addedAt: Long,
)

data class Changes(
    val unfollowedYou: List<IgUser>,
    val newFollowers: List<IgUser>,
    val youUnfollowed: List<IgUser>,
    val youFollowed: List<IgUser>,
) {
    val total: Int get() = unfollowedYou.size + newFollowers.size + youUnfollowed.size + youFollowed.size
}

private val usernameRe = Regex("^[a-z0-9._]{1,30}$")
private val profileLinkRe = Regex("instagram\\.com/([^/?#]+)", RegexOption.IGNORE_CASE)

fun cleanUsername(input: String): String {
    val s = input.trim()
    val fromLink = profileLinkRe.find(s)?.groupValues?.get(1) ?: s
    return fromLink.removePrefix("@").lowercase()
}

fun isValidUsername(username: String): Boolean = usernameRe.matches(username)

object Lists {
    private val _excluded = MutableStateFlow<List<Excluded>>(emptyList())
    val excluded: StateFlow<List<Excluded>> = _excluded.asStateFlow()

    init {
        reloadExcluded()
    }

    @Synchronized
    private fun reloadExcluded() {
        _excluded.value = Db.db.rawQuery("SELECT ig_user_id, username, full_name, pic, added_at FROM exceptions ORDER BY added_at DESC", null).use { c ->
            buildList { while (c.moveToNext()) add(Excluded(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))) }
        }
    }

    fun isExcluded(user: IgUser, excluded: List<Excluded>): Boolean =
        excluded.any { it.id == user.id || it.username.equals(user.username, ignoreCase = true) }

    fun exclude(user: IgUser) = restore(Excluded(user.id, user.username, user.fullName, user.pic, System.currentTimeMillis()))

    fun excludeUsername(username: String) {
        val found = Db.db.rawQuery(
            "SELECT ig_user_id, username, full_name, pic FROM snapshot_users WHERE username = ? ORDER BY snapshot_id DESC LIMIT 1",
            arrayOf(username),
        ).use { c -> if (c.moveToFirst()) IgUser(c.getString(0), c.getString(1), c.getString(2), c.getString(3), false) else null }
        exclude(found ?: IgUser("@$username", username, "", "", false))
    }

    fun restore(e: Excluded) {
        Db.db.insertWithOnConflict(
            "exceptions", null,
            ContentValues().apply {
                put("ig_user_id", e.id)
                put("username", e.username)
                put("full_name", e.fullName)
                put("pic", e.pic)
                put("added_at", e.addedAt)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        reloadExcluded()
    }

    fun unexclude(user: IgUser) {
        Db.db.delete("exceptions", "ig_user_id = ? OR username = ?", arrayOf(user.id, user.username))
        reloadExcluded()
    }

    fun setArchived(snapshotId: Long, archived: Boolean) {
        Db.db.execSQL("UPDATE snapshots SET archived = ? WHERE id = ?", arrayOf<Any>(if (archived) 1 else 0, snapshotId))
        Db.refresh()
    }

    fun delete(snapshotId: Long) {
        Db.db.delete("snapshots", "id = ?", arrayOf(snapshotId.toString()))
        Db.refresh()
    }

    fun previousComplete(snapshot: Snapshot): Snapshot? =
        Db.snapshots.value
            .filter {
                it.id != snapshot.id && it.status == Status.DONE && it.complete && it.createdAt < snapshot.createdAt &&
                    (it.targetIgId == snapshot.targetIgId && snapshot.targetIgId.isNotEmpty() || it.targetUsername.equals(snapshot.targetUsername, ignoreCase = true))
            }
            .maxByOrNull { it.createdAt }

    fun changes(current: List<IgUser>, previous: List<IgUser>): Changes {
        val followers = current.filter { it.follower }.mapTo(HashSet()) { it.id }
        val following = current.filter { it.following }.mapTo(HashSet()) { it.id }
        val prevFollowers = previous.filter { it.follower }.mapTo(HashSet()) { it.id }
        val prevFollowing = previous.filter { it.following }.mapTo(HashSet()) { it.id }
        return Changes(
            unfollowedYou = previous.filter { it.follower && it.id !in followers },
            newFollowers = current.filter { it.follower && it.id !in prevFollowers },
            youUnfollowed = previous.filter { it.following && it.id !in following },
            youFollowed = current.filter { it.following && it.id !in prevFollowing },
        )
    }

    fun resumeIds(snapshotId: Long): Pair<List<String>, List<String>> {
        val followers = mutableListOf<String>()
        val following = mutableListOf<String>()
        Db.db.rawQuery("SELECT ig_user_id, follower, following FROM snapshot_users WHERE snapshot_id = ?", arrayOf(snapshotId.toString())).use { c ->
            while (c.moveToNext()) {
                if (c.getInt(1) == 1) followers.add(c.getString(0))
                if (c.getInt(2) == 1) following.add(c.getString(0))
            }
        }
        return followers to following
    }

    fun reopen(snapshotId: Long) {
        Db.update(
            snapshotId,
            ContentValues().apply {
                put("status", Status.RUNNING)
                putNull("error_code")
                putNull("error_message")
                put("phase", "")
            },
        )
    }
}
