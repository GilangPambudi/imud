package dev.pambudi.imud.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Snapshot(
    val id: Long,
    val ownerIgId: String,
    val targetIgId: String,
    val targetUsername: String,
    val targetFullName: String,
    val targetPic: String,
    val targetVerified: Boolean,
    val followersCount: Int,
    val followingCount: Int,
    val fetchedFollowers: Int,
    val fetchedFollowing: Int,
    val status: String,
    val complete: Boolean,
    val archived: Boolean,
    val phase: String,
    val errorCode: String?,
    val errorMessage: String?,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val missing: Int
        get() = (followersCount - fetchedFollowers).coerceAtLeast(0) + (followingCount - fetchedFollowing).coerceAtLeast(0)
}

data class IgUser(
    val id: String,
    val username: String,
    val fullName: String,
    val pic: String,
    val verified: Boolean,
    val follower: Boolean = false,
    val following: Boolean = false,
    val position: Int = 0,
)

object Status {
    const val RUNNING = "running"
    const val DONE = "done"
    const val FAILED = "failed"
    const val CANCELLED = "cancelled"
}

private class Helper(context: Context) : SQLiteOpenHelper(context, "imud.db", null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE ig_accounts (
                ig_user_id TEXT PRIMARY KEY, username TEXT NOT NULL, full_name TEXT NOT NULL DEFAULT '',
                pic TEXT NOT NULL DEFAULT '', active INTEGER NOT NULL DEFAULT 0, last_login_at INTEGER NOT NULL DEFAULT 0)""",
        )
        db.execSQL(
            """CREATE TABLE snapshots (
                id INTEGER PRIMARY KEY AUTOINCREMENT, owner_ig_id TEXT NOT NULL, target_ig_id TEXT NOT NULL DEFAULT '',
                target_username TEXT NOT NULL DEFAULT '', target_full_name TEXT NOT NULL DEFAULT '',
                target_pic TEXT NOT NULL DEFAULT '', target_verified INTEGER NOT NULL DEFAULT 0,
                followers_count INTEGER NOT NULL DEFAULT 0, following_count INTEGER NOT NULL DEFAULT 0,
                fetched_followers INTEGER NOT NULL DEFAULT 0, fetched_following INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL, complete INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0,
                phase TEXT NOT NULL DEFAULT '', error_code TEXT, error_message TEXT,
                cursor_followers TEXT, cursor_following TEXT, source TEXT NOT NULL DEFAULT 'manual',
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)""",
        )
        db.execSQL("CREATE INDEX idx_snapshots_target ON snapshots(target_ig_id, created_at)")
        db.execSQL("CREATE INDEX idx_snapshots_archived ON snapshots(archived)")
        db.execSQL(
            """CREATE TABLE snapshot_users (
                snapshot_id INTEGER NOT NULL REFERENCES snapshots(id) ON DELETE CASCADE,
                ig_user_id TEXT NOT NULL, username TEXT NOT NULL, full_name TEXT NOT NULL DEFAULT '',
                pic TEXT NOT NULL DEFAULT '', verified INTEGER NOT NULL DEFAULT 0,
                follower INTEGER NOT NULL DEFAULT 0, following INTEGER NOT NULL DEFAULT 0,
                position INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (snapshot_id, ig_user_id))""",
        )
        db.execSQL("CREATE INDEX idx_users_lists ON snapshot_users(snapshot_id, follower, following)")
        db.execSQL(
            """CREATE TABLE exceptions (
                ig_user_id TEXT PRIMARY KEY, username TEXT NOT NULL, full_name TEXT NOT NULL DEFAULT '',
                pic TEXT NOT NULL DEFAULT '', added_at INTEGER NOT NULL)""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

object Db {
    private lateinit var helper: Helper
    internal val db: SQLiteDatabase get() = helper.writableDatabase

    private val _snapshots = MutableStateFlow<List<Snapshot>>(emptyList())
    val snapshots: StateFlow<List<Snapshot>> = _snapshots.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (::helper.isInitialized) return
        helper = Helper(context.applicationContext)
        refresh()
    }

    @Synchronized
    fun refresh() {
        _snapshots.value = db.rawQuery("SELECT * FROM snapshots ORDER BY created_at DESC", null).use { c ->
            buildList { while (c.moveToNext()) add(c.toSnapshot()) }
        }
    }

    fun snapshot(id: Long): Snapshot? = _snapshots.value.firstOrNull { it.id == id }

    fun create(ownerIgId: String, targetIgId: String, targetUsername: String, source: String): Long {
        val now = System.currentTimeMillis()
        val id = db.insertOrThrow(
            "snapshots", null,
            ContentValues().apply {
                put("owner_ig_id", ownerIgId)
                put("target_ig_id", targetIgId)
                put("target_username", targetUsername)
                put("status", Status.RUNNING)
                put("source", source)
                put("created_at", now)
                put("updated_at", now)
            },
        )
        refresh()
        return id
    }

    fun update(id: Long, values: ContentValues) {
        values.put("updated_at", System.currentTimeMillis())
        db.update("snapshots", values, "id = ?", arrayOf(id.toString()))
        refresh()
    }

    fun addUsers(snapshotId: Long, kind: String, users: List<IgUser>, startPosition: Int) {
        val flag = if (kind == "followers") "follower" else "following"
        val d = db
        d.beginTransaction()
        try {
            users.forEachIndexed { i, u ->
                d.insertWithOnConflict(
                    "snapshot_users", null,
                    ContentValues().apply {
                        put("snapshot_id", snapshotId)
                        put("ig_user_id", u.id)
                        put("username", u.username)
                        put("full_name", u.fullName)
                        put("pic", u.pic)
                        put("verified", u.verified)
                        put("position", startPosition + i)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                d.execSQL(
                    "UPDATE snapshot_users SET $flag = 1 WHERE snapshot_id = ? AND ig_user_id = ?",
                    arrayOf<Any>(snapshotId, u.id),
                )
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    fun users(snapshotId: Long): List<IgUser> =
        db.rawQuery(
            "SELECT ig_user_id, username, full_name, pic, verified, follower, following, position FROM snapshot_users WHERE snapshot_id = ? ORDER BY position",
            arrayOf(snapshotId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        IgUser(
                            id = c.getString(0), username = c.getString(1), fullName = c.getString(2), pic = c.getString(3),
                            verified = c.getInt(4) == 1, follower = c.getInt(5) == 1, following = c.getInt(6) == 1, position = c.getInt(7),
                        ),
                    )
                }
            }
        }

    fun counts(snapshotId: Long): IntArray =
        db.rawQuery(
            """SELECT COALESCE(SUM(following = 1 AND follower = 0), 0), COALESCE(SUM(follower = 1 AND following = 0), 0),
                COALESCE(SUM(follower = 1 AND following = 1), 0) FROM snapshot_users WHERE snapshot_id = ?""",
            arrayOf(snapshotId.toString()),
        ).use { c -> if (c.moveToFirst()) intArrayOf(c.getInt(0), c.getInt(1), c.getInt(2)) else IntArray(3) }

    /** Pagination cursor per list: null = not started, [CURSOR_DONE] = all pages read, else Instagram's next_max_id. */
    fun cursors(id: Long): Pair<String?, String?> =
        db.rawQuery("SELECT cursor_followers, cursor_following FROM snapshots WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.getString(0) to c.getString(1) else null to null
        }

    fun saveCursor(id: Long, kind: String, cursor: String?) {
        val column = if (kind == "followers") "cursor_followers" else "cursor_following"
        db.update(
            "snapshots",
            ContentValues().apply {
                if (cursor == null) putNull(column) else put(column, cursor)
                put("updated_at", System.currentTimeMillis())
            },
            "id = ?", arrayOf(id.toString()),
        )
    }

    const val CURSOR_DONE = "__done__"

    /** Prefix of the made-up id of an account known only by its username (read off the Instagram app's screen). */
    const val USERNAME_ID_PREFIX = "u:"

    /** Every account any snapshot has seen with a real Instagram id, by username (newest snapshot wins). */
    fun knownByUsername(): Map<String, IgUser> =
        db.rawQuery(
            "SELECT ig_user_id, username, full_name, pic, verified FROM snapshot_users WHERE ig_user_id NOT LIKE 'u:%' ORDER BY snapshot_id",
            null,
        ).use { c ->
            val out = HashMap<String, IgUser>()
            while (c.moveToNext()) {
                val u = IgUser(id = c.getString(0), username = c.getString(1), fullName = c.getString(2), pic = c.getString(3), verified = c.getInt(4) == 1)
                out[u.username.lowercase()] = u
            }
            out
        }

    fun failStaleRunning(message: String) {
        db.update(
            "snapshots",
            ContentValues().apply {
                put("status", Status.FAILED)
                put("error_code", "timeout")
                put("error_message", message)
                put("updated_at", System.currentTimeMillis())
            },
            "status = ?", arrayOf(Status.RUNNING),
        )
        refresh()
    }

    private fun Cursor.str(name: String): String = getString(getColumnIndexOrThrow(name)) ?: ""
    private fun Cursor.strOrNull(name: String): String? = getString(getColumnIndexOrThrow(name))
    private fun Cursor.int(name: String): Int = getInt(getColumnIndexOrThrow(name))
    private fun Cursor.long(name: String): Long = getLong(getColumnIndexOrThrow(name))

    private fun Cursor.toSnapshot() = Snapshot(
        id = long("id"),
        ownerIgId = str("owner_ig_id"),
        targetIgId = str("target_ig_id"),
        targetUsername = str("target_username"),
        targetFullName = str("target_full_name"),
        targetPic = str("target_pic"),
        targetVerified = int("target_verified") == 1,
        followersCount = int("followers_count"),
        followingCount = int("following_count"),
        fetchedFollowers = int("fetched_followers"),
        fetchedFollowing = int("fetched_following"),
        status = str("status"),
        complete = int("complete") == 1,
        archived = int("archived") == 1,
        phase = str("phase"),
        errorCode = strOrNull("error_code"),
        errorMessage = strOrNull("error_message"),
        source = str("source"),
        createdAt = long("created_at"),
        updatedAt = long("updated_at"),
    )
}
