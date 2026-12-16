"use client";

import { Loader2 } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import { Progress } from "@/components/ui/progress";

type Status = {
  status: "running" | "done" | "failed";
  phase: string;
  error: string | null;
  followersCount: number;
  followingCount: number;
  expectedFollowers: number;
  expectedFollowing: number;
};

export function SnapshotProgress({ id, initial }: { id: number; initial: Status }) {
  const router = useRouter();
  const [state, setState] = useState(initial);

  useEffect(() => {
    let stopped = false;
    const timer = setInterval(async () => {
      try {
        const res = await fetch(`/api/snapshots/${id}`, { cache: "no-store" });
        if (!res.ok || stopped) return;
        const next = (await res.json()) as Status;
        setState(next);
        if (next.status !== "running") {
          stopped = true;
          clearInterval(timer);
          if (next.status === "done") toast.success("Snapshot selesai.");
          router.refresh();
        }
      } catch {}
    }, 3000);
    return () => {
      stopped = true;
      clearInterval(timer);
    };
  }, [id, router]);

  return (
    <div className="bg-card space-y-4 rounded-2xl border p-4 sm:p-6">
      <p className="flex items-start gap-2 text-sm" aria-live="polite">
        <Loader2 aria-hidden className="text-primary mt-0.5 size-4 shrink-0 animate-spin" />
        <span>{state.phase || "Menunggu"}…</span>
      </p>
      <div className="grid gap-4 sm:grid-cols-2">
        <ProgressRow label="Followers" count={state.followersCount} total={state.expectedFollowers} />
        <ProgressRow label="Following" count={state.followingCount} total={state.expectedFollowing} />
      </div>
      <p className="text-muted-foreground text-xs">Halaman ini boleh ditutup. Proses tetap jalan selama server menyala.</p>
    </div>
  );
}

function ProgressRow({ label, count, total }: { label: string; count: number; total: number }) {
  const value = total ? Math.min(100, (count / total) * 100) : 0;
  return (
    <div className="space-y-1.5">
      <div className="flex justify-between gap-2 text-sm">
        <span>{label}</span>
        <span className="text-muted-foreground tabular-nums">
          {count.toLocaleString("id-ID")} / {total ? total.toLocaleString("id-ID") : "?"}
        </span>
      </div>
      <Progress value={value} aria-label={label} />
    </div>
  );
}
