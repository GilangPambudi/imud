import { and, desc, eq, lt, ne, sql } from "drizzle-orm";
import { changes, classify, mergeLists, type SnapshotUser } from "./compare";
import { db } from "./db";
import { snapshots, snapshotUsers } from "./db/schema";
import { apifyEnabled, apifyList } from "./apify";
import {
  fillBySearch,
  getList,
  getProfile,
  hasCookieSlot,
  IgError,
  isComplete,
  withInstagram,
  type IgUser,
} from "./instagram";

const CHUNK = 500;
const STALE_MINUTES = 5;

export class SnapshotBusyError extends Error {}

async function ensureIdle() {
  await db()
    .update(snapshots)
    .set({ status: "failed", error: "Proses terhenti (server mati atau restart).", phase: "" })
    .where(
      and(
        eq(snapshots.status, "running"),
        lt(snapshots.updatedAt, sql`now() - interval ${STALE_MINUTES} minute`),
      ),
    );
  const [running] = await db().select({ id: snapshots.id }).from(snapshots).where(eq(snapshots.status, "running"));
  if (running) throw new SnapshotBusyError("Masih ada snapshot yang berjalan.");
}

function updater(id: number) {
  return (values: Partial<typeof snapshots.$inferInsert>) =>
    db().update(snapshots).set(values).where(eq(snapshots.id, id));
}

async function saveResult(
  id: number,
  followers: { users: IgUser[]; complete: boolean },
  following: { users: IgUser[]; complete: boolean },
) {
  const users = mergeLists(followers.users, following.users);
  await db().transaction(async (tx) => {
    await tx.delete(snapshotUsers).where(eq(snapshotUsers.snapshotId, id));
    for (let i = 0; i < users.length; i += CHUNK) {
      await tx.insert(snapshotUsers).values(
        users.slice(i, i + CHUNK).map((u) => ({
          snapshotId: id,
          igUserId: u.id,
          username: u.username,
          fullName: u.fullName.slice(0, 255),
          pic: u.pic,
          verified: u.verified,
          follower: u.follower,
          following: u.following,
        })),
      );
    }
    await tx
      .update(snapshots)
      .set({
        status: "done",
        phase: "",
        error: null,
        followersCount: followers.users.length,
        followingCount: following.users.length,
        complete: followers.complete && following.complete,
      })
      .where(eq(snapshots.id, id));
  });
}

function errorMessage(error: unknown) {
  if (!(error instanceof IgError)) console.error(error);
  return (error instanceof IgError ? error.message : "Terjadi kesalahan tak terduga.").slice(0, 255);
}

export async function completeSnapshot(id: number) {
  await ensureIdle();
  const [row] = await db().select().from(snapshots).where(eq(snapshots.id, id));
  if (!row || row.status !== "done" || row.complete || !row.igUserId) {
    throw new SnapshotBusyError("Snapshot ini nggak bisa dilengkapi.");
  }
  await updater(id)({ status: "running", phase: "Membuka Instagram", error: null });
  void runComplete(row);
}

type ListResult = { users: IgUser[]; complete: boolean };

async function withBackupAccount(
  userId: string,
  expected: { followers: number; following: number },
  result: { followers: ListResult; following: ListResult },
  update: ReturnType<typeof updater>,
) {
  if ((result.followers.complete && result.following.complete) || !hasCookieSlot(2)) return result;
  return withInstagram(async (page) => {
    const followers = result.followers.complete
      ? result.followers
      : await getList(page, userId, "followers", expected.followers, (count, note) =>
          update({ followersCount: count, phase: `Akun cadangan: ${note}`.slice(0, 255) }),
        result.followers.users);
    const following = result.following.complete
      ? result.following
      : await getList(page, userId, "following", expected.following, (count, note) =>
          update({ followingCount: count, phase: `Akun cadangan: ${note}`.slice(0, 255) }),
        result.following.users);
    return { followers, following };
  }, 2);
}

async function runComplete(row: typeof snapshots.$inferSelect) {
  const update = updater(row.id);
  try {
    const existing = await usersOf(row.id);
    const asMap = (key: "follower" | "following") =>
      new Map(existing.filter((u) => u[key]).map((u) => [u.id, u] as const));
    const primary = await withInstagram(async (page) => {
      const followers = await fillBySearch(page, row.igUserId, "followers", row.expectedFollowers, asMap("follower"), (count, note) =>
        update({ followersCount: count, phase: note.slice(0, 255) }),
      );
      const following = await fillBySearch(page, row.igUserId, "following", row.expectedFollowing, asMap("following"), (count, note) =>
        update({ followingCount: count, phase: note.slice(0, 255) }),
      );
      return { followers, following };
    });
    const result = await withBackupAccount(
      row.igUserId,
      { followers: row.expectedFollowers, following: row.expectedFollowing },
      primary,
      update,
    );
    await update({ phase: "Menyimpan" });
    await saveResult(row.id, result.followers, result.following);
  } catch (error) {
    await update({
      status: "done",
      phase: "",
      followersCount: row.followersCount,
      followingCount: row.followingCount,
      error: `Gagal melengkapi: ${errorMessage(error)}`.slice(0, 255),
    }).catch(console.error);
  }
}

export type SnapshotSource = "session" | "apify";

export async function startSnapshot(username: string, source: SnapshotSource) {
  if (source === "apify" && !apifyEnabled()) throw new SnapshotBusyError("APIFY_TOKEN belum diisi di .env.local.");
  await ensureIdle();

  const [{ id }] = await db()
    .insert(snapshots)
    .values({
      igUserId: "",
      username,
      pic: "",
      followersCount: 0,
      followingCount: 0,
      status: "running",
      phase: "Membuka Instagram",
    })
    .$returningId();

  void (source === "apify" ? runApifySnapshot(id, username) : runSnapshot(id, username));
  return id;
}

async function runApifySnapshot(id: number, username: string) {
  const update = updater(id);
  try {
    const profile = await withInstagram((page) => getProfile(page, username));
    await update({
      igUserId: profile.id,
      fullName: profile.fullName.slice(0, 255),
      pic: profile.pic,
      verified: profile.verified,
      expectedFollowers: profile.followers,
      expectedFollowing: profile.following,
      phase: "Apify menarik followers",
    });
    const followers = await apifyList(username, "followers", profile.followers, (note) =>
      update({ phase: note.slice(0, 255) }),
    );
    await update({ followersCount: followers.length, phase: "Apify menarik following" });
    const following = await apifyList(username, "following", profile.following, (note) =>
      update({ phase: note.slice(0, 255) }),
    );
    await update({ followingCount: following.length, phase: "Menyimpan" });
    await saveResult(
      id,
      { users: followers, complete: isComplete(followers.length, profile.followers) },
      { users: following, complete: isComplete(following.length, profile.following) },
    );
  } catch (error) {
    await update({ status: "failed", phase: "", error: errorMessage(error) }).catch(console.error);
  }
}

async function runSnapshot(id: number, username: string) {
  const update = updater(id);

  try {
    const primary = await withInstagram(async (page) => {
      const profile = await getProfile(page, username);
      await update({
        igUserId: profile.id,
        fullName: profile.fullName.slice(0, 255),
        pic: profile.pic,
        verified: profile.verified,
        expectedFollowers: profile.followers,
        expectedFollowing: profile.following,
        phase: "Menarik followers",
      });
      const followers = await getList(page, profile.id, "followers", profile.followers, (count, note) =>
        update({ followersCount: count, phase: note.slice(0, 255) }),
      );
      const following = await getList(page, profile.id, "following", profile.following, (count, note) =>
        update({ followingCount: count, phase: note.slice(0, 255) }),
      );
      return { profile, followers, following };
    });
    const result = await withBackupAccount(
      primary.profile.id,
      { followers: primary.profile.followers, following: primary.profile.following },
      primary,
      update,
    );

    await update({ phase: "Menyimpan" });
    await saveResult(id, result.followers, result.following);
  } catch (error) {
    await update({ status: "failed", phase: "", error: errorMessage(error) }).catch(console.error);
  }
}

export function listSnapshots(archived: boolean) {
  return db()
    .select()
    .from(snapshots)
    .where(eq(snapshots.archived, archived))
    .orderBy(desc(snapshots.id))
    .limit(200);
}

export async function countArchived() {
  const [row] = await db()
    .select({ n: sql<number>`count(*)` })
    .from(snapshots)
    .where(eq(snapshots.archived, true));
  return Number(row?.n ?? 0);
}

export async function hasRunningSnapshot() {
  const [row] = await db().select({ id: snapshots.id }).from(snapshots).where(eq(snapshots.status, "running"));
  return Boolean(row);
}

export async function setArchived(id: number, archived: boolean) {
  const [result] = await db()
    .update(snapshots)
    .set({ archived })
    .where(and(eq(snapshots.id, id), ne(snapshots.status, "running")));
  return result.affectedRows > 0;
}

export async function getSnapshotStatus(id: number) {
  const [row] = await db()
    .select({
      status: snapshots.status,
      phase: snapshots.phase,
      error: snapshots.error,
      followersCount: snapshots.followersCount,
      followingCount: snapshots.followingCount,
      expectedFollowers: snapshots.expectedFollowers,
      expectedFollowing: snapshots.expectedFollowing,
    })
    .from(snapshots)
    .where(eq(snapshots.id, id));
  return row ?? null;
}

async function usersOf(snapshotId: number): Promise<SnapshotUser[]> {
  const rows = await db().select().from(snapshotUsers).where(eq(snapshotUsers.snapshotId, snapshotId));
  return rows.map((r) => ({
    id: r.igUserId,
    username: r.username,
    fullName: r.fullName,
    pic: r.pic,
    verified: r.verified,
    follower: r.follower,
    following: r.following,
  }));
}

export async function getSnapshotView(id: number) {
  const [snapshot] = await db().select().from(snapshots).where(eq(snapshots.id, id));
  if (!snapshot) return null;
  if (snapshot.status !== "done") return { snapshot, previous: null, lists: null, changes: null };

  const [previous] = await db()
    .select()
    .from(snapshots)
    .where(
      and(
        eq(snapshots.igUserId, snapshot.igUserId),
        eq(snapshots.status, "done"),
        eq(snapshots.complete, true),
        eq(snapshots.archived, false),
        lt(snapshots.id, id),
      ),
    )
    .orderBy(desc(snapshots.id))
    .limit(1);
  const current = await usersOf(id);
  return {
    snapshot,
    previous: previous ?? null,
    lists: classify(current),
    changes: previous && snapshot.complete ? changes(current, await usersOf(previous.id)) : null,
  };
}
