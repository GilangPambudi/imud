"use client";

import { Loader2, Upload } from "lucide-react";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";

export function CookieUpload({ slot }: { slot: 1 | 2 }) {
  const router = useRouter();
  const input = useRef<HTMLInputElement>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function upload(file: File) {
    setPending(true);
    setError(null);
    try {
      const res = await fetch("/api/cookies", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ slot, text: await file.text() }),
      });
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body.error ?? `HTTP ${res.status}`);
      toast.success("Cookie diperbarui.");
      router.refresh();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Gagal mengunggah cookie.");
    } finally {
      setPending(false);
      if (input.current) input.current.value = "";
    }
  }

  return (
    <div className="space-y-3">
      <input
        ref={input}
        id={`cookie-file-${slot}`}
        type="file"
        accept=".txt,text/plain"
        className="sr-only"
        aria-describedby={error ? `cookie-error-${slot}` : `cookie-help-${slot}`}
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (file) void upload(file);
        }}
      />
      <Button size="lg" className="w-full sm:w-auto" disabled={pending} onClick={() => input.current?.click()}>
        {pending ? <Loader2 aria-hidden className="animate-spin" /> : <Upload aria-hidden />}
        Unggah cookies.txt
      </Button>
      <p id={`cookie-help-${slot}`} className="text-muted-foreground text-sm text-pretty">
        Ekspor cookie instagram.com (format Netscape) dari browser yang sedang login akun session, lalu unggah di sini.
        File lama langsung diganti.
      </p>
      {error && (
        <p id={`cookie-error-${slot}`} role="alert" className="text-destructive text-sm">
          {error}
        </p>
      )}
    </div>
  );
}
