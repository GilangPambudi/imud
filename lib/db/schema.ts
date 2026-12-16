import {
  bigint,
  boolean,
  index,
  int,
  mysqlEnum,
  mysqlTable,
  primaryKey,
  serial,
  text,
  timestamp,
  varchar,
} from "drizzle-orm/mysql-core";

export const snapshots = mysqlTable(
  "snapshots",
  {
    id: serial("id").primaryKey(),
    igUserId: varchar("ig_user_id", { length: 32 }).notNull(),
    username: varchar("username", { length: 30 }).notNull(),
    fullName: varchar("full_name", { length: 255 }).notNull().default(""),
    pic: text("pic").notNull(),
    verified: boolean("verified").notNull().default(false),
    followersCount: int("followers_count").notNull(),
    followingCount: int("following_count").notNull(),
    expectedFollowers: int("expected_followers").notNull().default(0),
    expectedFollowing: int("expected_following").notNull().default(0),
    status: mysqlEnum("status", ["running", "done", "failed"]).notNull().default("done"),
    complete: boolean("complete").notNull().default(false),
    archived: boolean("archived").notNull().default(false),
    phase: varchar("phase", { length: 255 }).notNull().default(""),
    error: varchar("error", { length: 255 }),
    createdAt: timestamp("created_at").notNull().defaultNow(),
    updatedAt: timestamp("updated_at").notNull().defaultNow().onUpdateNow(),
  },
  (t) => [index("snapshots_ig_user_created").on(t.igUserId, t.createdAt)],
);

export const snapshotUsers = mysqlTable(
  "snapshot_users",
  {
    snapshotId: bigint("snapshot_id", { mode: "number", unsigned: true })
      .notNull()
      .references(() => snapshots.id, { onDelete: "cascade" }),
    igUserId: varchar("ig_user_id", { length: 32 }).notNull(),
    username: varchar("username", { length: 30 }).notNull(),
    fullName: varchar("full_name", { length: 255 }).notNull().default(""),
    pic: text("pic").notNull(),
    verified: boolean("verified").notNull().default(false),
    follower: boolean("follower").notNull(),
    following: boolean("following").notNull(),
  },
  (t) => [primaryKey({ columns: [t.snapshotId, t.igUserId] })],
);
