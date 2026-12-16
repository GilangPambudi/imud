"use client";

import { Loader2, SearchCheck } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";

export function CompleteButton({ id }: { id: number }) {
  const router = useRouter();
  const [pending, setPending] = useState(false);

  async function start() {
    setPending(true);
    try {
      const res = await fetch(`/api/snapshots/${id}`, { method: "POST" });
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body.error ?? `HTTP ${res.status}`);
      toast.success("Melengkapi snapshot di background.");
      router.refresh();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Gagal memulai.");
      setPending(false);
    }
  }

  return (
    <Button className="h-11 w-full px-3" disabled={pending} onClick={start}>
      {pending ? <Loader2 aria-hidden className="animate-spin" /> : <SearchCheck aria-hidden />}
      Lengkapi
    </Button>
  );
}
