"use client";

import { Archive, ArchiveRestore, Loader2 } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";

export function ArchiveButton({ id, archived }: { id: number; archived: boolean }) {
  const router = useRouter();
  const [pending, setPending] = useState(false);

  async function toggle() {
    setPending(true);
    try {
      const res = await fetch(`/api/snapshots/${id}`, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ archived: !archived }),
      });
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body.error ?? `HTTP ${res.status}`);
      toast.success(archived ? "Snapshot dikeluarkan dari arsip." : "Snapshot diarsipkan.");
      router.refresh();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Gagal mengubah arsip.");
    } finally {
      setPending(false);
    }
  }

  return (
    <Button variant="outline" className="h-11 w-full px-3" disabled={pending} onClick={toggle}>
      {pending ? <Loader2 aria-hidden className="animate-spin" /> : archived ? <ArchiveRestore aria-hidden /> : <Archive aria-hidden />}
      {archived ? "Keluarkan" : "Arsipkan"}
    </Button>
  );
}
