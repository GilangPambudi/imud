package dev.pambudi.imud.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

data class IgAccount(val id: String, val username: String, val active: Boolean, val lastLoginAt: Long)

data class OwnerData(val ownerId: String, val snapshots: Int, val bytes: Long)

object Accounts {
    fun list(): List<IgAccount> =
        Db.db.rawQuery("SELECT ig_user_id, username, active, last_login_at FROM ig_accounts ORDER BY active DESC, last_login_at DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    add(IgAccount(id, Prefs.username(id) ?: c.getString(1).ifEmpty { id }, c.getInt(2) == 1, c.getLong(3)))
                }
            }
        }

    @Synchronized
    fun activate(userId: String) {
        val d = Db.db
        val wasActive = d.rawQuery("SELECT active FROM ig_accounts WHERE ig_user_id = ?", arrayOf(userId)).use { c ->
            c.moveToFirst() && c.getInt(0) == 1
        }
        val now = System.currentTimeMillis()
        d.insertWithOnConflict(
            "ig_accounts", null,
            ContentValues().apply {
                put("ig_user_id", userId)
                put("username", Prefs.username(userId).orEmpty())
                put("active", 1)
                put("last_login_at", now)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        d.execSQL("UPDATE ig_accounts SET active = 0 WHERE ig_user_id != ?", arrayOf<Any>(userId))
        val values = ContentValues().apply { put("active", 1) }
        if (!wasActive) values.put("last_login_at", now)
        Prefs.username(userId)?.let { values.put("username", it) }
        d.update("ig_accounts", values, "ig_user_id = ?", arrayOf(userId))
    }

    fun signOut(userId: String, deleteSnapshots: Boolean) {
        if (deleteSnapshots) {
            deleteSnapshots(userId)
            Db.db.delete("ig_accounts", "ig_user_id = ?", arrayOf(userId))
        } else {
            Db.db.update("ig_accounts", ContentValues().apply { put("active", 0) }, "ig_user_id = ?", arrayOf(userId))
        }
    }

    fun owners(): List<OwnerData> =
        Db.db.rawQuery(
            """SELECT s.owner_ig_id, COUNT(DISTINCT s.id),
                COALESCE(SUM(LENGTH(u.ig_user_id) + LENGTH(u.username) + LENGTH(u.full_name) + LENGTH(u.pic) + 32), 0)
                FROM snapshots s LEFT JOIN snapshot_users u ON u.snapshot_id = s.id
                GROUP BY s.owner_ig_id ORDER BY COUNT(DISTINCT s.id) DESC""",
            null,
        ).use { c ->
            buildList { while (c.moveToNext()) add(OwnerData(c.getString(0), c.getInt(1), c.getLong(2))) }
        }

    fun deleteSnapshots(ownerId: String) {
        Db.db.delete("snapshots", "owner_ig_id = ?", arrayOf(ownerId))
        Db.refresh()
    }
}
