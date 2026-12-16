import { ArrowLeft, BadgeCheck, CircleAlert, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { notFound, redirect } from "next/navigation";
import { allowedUser } from "@/auth";
import { ArchiveButton } from "@/components/archive-button";
import { CompleteButton } from "@/components/complete-button";
import { CopyUsername } from "@/components/copy-username";
import { SnapshotProgress } from "@/components/snapshot-progress";
import { StatusDot } from "@/components/status-dot";
import { Button } from "@/components/ui/button";
import { Avatar, UserTabs } from "@/components/user-list";
import { formatDate } from "@/lib/format";
import { getSnapshotView } from "@/lib/snapshots";

export default async function SnapshotPage({ params }: { params: Promise<{ id: string }> }) {
  if (!(await allowedUser())) redirect("/");
  const id = Number((await params).id);
  if (!Number.isSafeInteger(id) || id < 1) notFound();
  const view = await getSnapshotView(id);
  if (!view) notFound();
  const { snapshot, previous, lists, changes } = view;

  return (
      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <aside className="bg-card flex flex-col gap-5 rounded-2xl border p-4 sm:p-6 lg:sticky lg:top-24 lg:order-2">
          <Button
            asChild
            variant="ghost"
            className="text-muted-foreground hover:text-foreground -mt-1 -ml-2 h-10 w-fit gap-1.5 px-2 sm:-mt-2"
          >
            <Link href="/">
              <ArrowLeft aria-hidden />
              Semua snapshot
            </Link>
          </Button>
          <div className="flex items-center gap-4">
            <Avatar user={snapshot} size={64} />
            <div className="min-w-0">
              <h1 className="flex items-center gap-1 text-xl font-semibold tracking-tight">
                <CopyUsername username={snapshot.username} />
                {snapshot.verified && <BadgeCheck aria-label="Terverifikasi" className="text-primary size-5 shrink-0" />}
              </h1>
              {snapshot.fullName && <p className="text-muted-foreground truncate text-sm">{snapshot.fullName}</p>}
            </div>
          </div>

          <p className="text-muted-foreground flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
            <time dateTime={snapshot.createdAt.toISOString()}>{formatDate(snapshot.createdAt)}</time>
            <StatusDot status={snapshot.status} complete={snapshot.complete} />
            {snapshot.archived && <span>Diarsipkan</span>}
          </p>

          {snapshot.status === "done" && (
            <dl className="grid grid-cols-2 divide-x rounded-2xl border">
              <Stat label="Followers" value={snapshot.followersCount} expected={snapshot.expectedFollowers} />
              <Stat label="Following" value={snapshot.followingCount} expected={snapshot.expectedFollowing} />
            </dl>
          )}

          {snapshot.status === "done" && !snapshot.complete && (
            <div className="flex gap-3 rounded-2xl border border-amber-500/60 bg-amber-500/10 p-4 text-sm">
              <TriangleAlert aria-hidden className="mt-0.5 size-4 shrink-0 text-amber-600 dark:text-amber-400" />
              <p className="text-pretty">
                <span className="font-medium">Tidak lengkap.</span> Instagram nggak ngasih seluruh daftar, jadi
                sebagian akun bisa salah masuk kategori. Snapshot ini nggak dipakai sebagai pembanding.
              </p>
            </div>
          )}

          {snapshot.status === "done" && snapshot.error && (
            <p role="alert" className="text-destructive text-sm text-pretty">
              {snapshot.error}
            </p>
          )}

          {snapshot.status !== "running" && (
            <div className="grid auto-cols-fr grid-flow-col gap-2">
              {snapshot.status === "done" && !snapshot.complete && snapshot.igUserId && (
                <CompleteButton id={snapshot.id} />
              )}
              <ArchiveButton id={snapshot.id} archived={snapshot.archived} />
            </div>
          )}

          {snapshot.status === "failed" && (
            <div role="alert" className="border-destructive bg-destructive/10 flex gap-3 rounded-2xl border p-4 text-sm">
              <CircleAlert aria-hidden className="text-destructive mt-0.5 size-4 shrink-0" />
              <p className="text-pretty">
                <span className="text-destructive font-medium">Snapshot gagal.</span>{" "}
                {snapshot.error ?? "Penyebabnya nggak tercatat."}
              </p>
            </div>
          )}
        </aside>

        <div className="flex min-w-0 flex-col gap-6">
          {snapshot.status === "running" && (
            <SnapshotProgress
              id={snapshot.id}
              initial={{
                status: snapshot.status,
                phase: snapshot.phase,
                error: snapshot.error,
                followersCount: snapshot.followersCount,
                followingCount: snapshot.followingCount,
                expectedFollowers: snapshot.expectedFollowers,
                expectedFollowing: snapshot.expectedFollowing,
              }}
            />
          )}

          {lists && (
            <>
              <section aria-labelledby="result" className="bg-card space-y-4 overflow-hidden rounded-2xl border p-4 sm:p-6">
                <h2 id="result" className="font-semibold">
                  Hasil
                </h2>
                <UserTabs
                  label="Daftar hasil"
                  tabs={[
                    { value: "back", label: "Nggak follback", empty: "Semua yang di-follow, follow balik.", users: lists.notFollowingBack },
                    { value: "fans", label: "Fans", empty: "Semua follower sudah di-follow balik.", users: lists.fans },
                    { value: "mutual", label: "Mutual", empty: "Belum ada mutual.", users: lists.mutuals },
                  ]}
                />
              </section>

              <section aria-labelledby="changes" className="bg-card space-y-4 overflow-hidden rounded-2xl border p-4 sm:p-6">
                <div className="space-y-1">
                  <h2 id="changes" className="font-semibold">
                    Perubahan
                  </h2>
                  <p className="text-muted-foreground text-sm">
                    {changes && previous ? (
                      <>
                        Dibanding{" "}
                        <Link href={`/snapshots/${previous.id}`} className="text-foreground underline underline-offset-4">
                          snapshot {formatDate(previous.createdAt)}
                        </Link>
                      </>
                    ) : !snapshot.complete ? (
                      "Nggak dihitung karena snapshot ini tidak lengkap."
                    ) : (
                      "Belum ada snapshot lengkap sebelumnya untuk akun ini."
                    )}
                  </p>
                </div>
                {changes && (
                  <UserTabs
                    label="Jenis perubahan"
                    tabs={[
                      { value: "lost", label: "Unfollow kamu", empty: "Nggak ada yang unfollow.", users: changes.lostFollowers },
                      { value: "new", label: "Follower baru", empty: "Nggak ada follower baru.", users: changes.newFollowers },
                      { value: "unfollowed", label: "Kamu unfollow", empty: "Kamu nggak unfollow siapa pun.", users: changes.unfollowed },
                      { value: "following", label: "Following baru", empty: "Nggak ada following baru.", users: changes.newFollowing },
                    ]}
                  />
                )}
              </section>
            </>
          )}
        </div>
      </div>
  );
}

function Stat({ label, value, expected }: { label: string; value: number; expected: number }) {
  return (
    <div className="p-4">
      <dt className="text-muted-foreground text-xs font-medium tracking-wide uppercase">{label}</dt>
      <dd className="mt-1 text-xl font-semibold tabular-nums">
        {value.toLocaleString("id-ID")}
        {expected > 0 && expected !== value && (
          <span className="text-muted-foreground text-sm font-normal"> / {expected.toLocaleString("id-ID")}</span>
        )}
      </dd>
    </div>
  );
}
