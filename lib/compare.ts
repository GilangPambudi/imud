import type { IgUser } from "./instagram";

export type SnapshotUser = IgUser & { follower: boolean; following: boolean };

export function mergeLists(followers: IgUser[], following: IgUser[]): SnapshotUser[] {
  const users = new Map<string, SnapshotUser>();
  for (const u of followers) users.set(u.id, { ...u, follower: true, following: false });
  for (const u of following) {
    const existing = users.get(u.id);
    users.set(u.id, existing ? { ...existing, following: true } : { ...u, follower: false, following: true });
  }
  return [...users.values()];
}

export function classify(users: SnapshotUser[]) {
  return {
    notFollowingBack: users.filter((u) => u.following && !u.follower),
    fans: users.filter((u) => u.follower && !u.following),
    mutuals: users.filter((u) => u.follower && u.following),
  };
}

export function changes(current: SnapshotUser[], previous: SnapshotUser[]) {
  const now = new Map(current.map((u) => [u.id, u]));
  const before = new Map(previous.map((u) => [u.id, u]));
  return {
    lostFollowers: previous.filter((u) => u.follower && !now.get(u.id)?.follower),
    newFollowers: current.filter((u) => u.follower && !before.get(u.id)?.follower),
    unfollowed: previous.filter((u) => u.following && !now.get(u.id)?.following),
    newFollowing: current.filter((u) => u.following && !before.get(u.id)?.following),
  };
}
