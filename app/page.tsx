import { ChevronRight } from "lucide-react";
import Link from "next/link";
import { allowedUser, signIn } from "@/auth";
import { NewSnapshot } from "@/components/new-snapshot";
import { StatusDot } from "@/components/status-dot";
import { Avatar } from "@/components/user-list";
import { Button } from "@/components/ui/button";
import { apifyEnabled } from "@/lib/apify";
import { formatDate } from "@/lib/format";
import { countArchived, hasRunningSnapshot, listSnapshots } from "@/lib/snapshots";

export default async function Home({
  searchParams,
}: {
  searchParams: Promise<{ error?: string; arsip?: string }>;
}) {
  const { error, arsip } = await searchParams;
  const showArchived = arsip === "1";
  if (!(await allowedUser())) {
    return (
      <section className="bg-card m-auto flex w-full max-w-md flex-col gap-6 rounded-2xl border p-6 sm:p-8">
        <div className="space-y-2">
          <h1 className="text-xl font-semibold tracking-tight text-balance">Siapa yang nggak follow balik?</h1>
          <p className="text-muted-foreground text-sm text-pretty">
            Tool pribadi. Masuk pakai akun Discord yang terdaftar.
          </p>
        </div>
        {error && (
          <p role="alert" className="text-destructive text-sm">
            {error === "AccessDenied" ? "Akun Discord ini nggak punya akses." : "Gagal masuk. Coba lagi."}
          </p>
        )}
        <form
          action={async () => {
            "use server";
            await signIn("discord", { redirectTo: "/" });
          }}
        >
          <Button type="submit" size="lg" className="w-full">
            Masuk dengan Discord
          </Button>
        </form>
      </section>
    );
  }

  let history: Awaited<ReturnType<typeof listSnapshots>> | null = null;
  let archivedCount = 0;
  let busy = false;
  try {
    [history, archivedCount, busy] = await Promise.all([
      listSnapshots(showArchived),
      countArchived(),
      hasRunningSnapshot(),
    ]);
  } catch (e) {
    console.error(e);
  }

  return (
    <div className="flex flex-col gap-6">
      <NewSnapshot busy={busy} apify={apifyEnabled()} />

      <section aria-labelledby="history" className="bg-card rounded-2xl border">
        <div className="flex items-center justify-between gap-3 p-4 sm:px-5">
          <h2 id="history" className="font-semibold">
            {showArchived ? "Arsip" : "Riwayat snapshot"}
            {history && history.length > 0 ? ` (${history.length})` : ""}
          </h2>
          {(showArchived || archivedCount > 0) && (
            <Button asChild variant="ghost" size="sm" className="text-muted-foreground h-9">
              <Link href={showArchived ? "/" : "/?arsip=1"}>
                {showArchived ? "Kembali ke riwayat" : `Arsip (${archivedCount})`}
              </Link>
            </Button>
          )}
        </div>
        {history === null ? (
          <p role="alert" className="text-destructive border-t p-4 text-sm sm:px-5">
            Database nggak bisa dibuka. Cek <code>DATABASE_URL</code> dan jalankan <code>npm run db:migrate</code>.
          </p>
        ) : history.length === 0 ? (
          <p className="text-muted-foreground border-t p-4 text-sm sm:px-5">
            {showArchived ? "Arsip kosong." : "Belum ada snapshot."}
          </p>
        ) : (
          <ul className="divide-y border-t">
            {history.map((s) => (
              <li key={s.id}>
                <Link
                  href={`/snapshots/${s.id}`}
                  className="hover:bg-secondary/50 focus-visible:bg-secondary/50 flex items-center gap-3 px-4 py-3 transition-colors outline-none last:rounded-b-2xl sm:px-5"
                >
                  <Avatar user={s} size={40} />
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-medium">@{s.username}</p>
                    <p className="text-muted-foreground flex flex-wrap items-center gap-x-3 text-sm">
                      <time dateTime={s.createdAt.toISOString()}>{formatDate(s.createdAt)}</time>
                      <StatusDot status={s.status} complete={s.complete} />
                    </p>
                  </div>
                  <p className="text-muted-foreground hidden text-sm tabular-nums sm:block">
                    {s.followersCount.toLocaleString("id-ID")} followers · {s.followingCount.toLocaleString("id-ID")}{" "}
                    following
                  </p>
                  <ChevronRight aria-hidden className="text-muted-foreground size-4 shrink-0" />
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
