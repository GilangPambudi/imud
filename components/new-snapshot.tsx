"use client";

import { Camera, Loader2 } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

const SOURCES = [
  { value: "apify", label: "Apify", hint: "Lengkap, akun harus publik saat dijalankan" },
  { value: "session", label: "Session", hint: "Akun boleh private, hasil bisa tidak lengkap" },
] as const;

export function NewSnapshot({ busy, apify }: { busy: boolean; apify: boolean }) {
  const router = useRouter();
  const [username, setUsername] = useState("");
  const [source, setSource] = useState<"apify" | "session">(apify ? "apify" : "session");
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function start(event: React.FormEvent) {
    event.preventDefault();
    setStarting(true);
    setError(null);
    try {
      const res = await fetch("/api/snapshots", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, source }),
      });
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body.error ?? `Request gagal (HTTP ${res.status}).`);
      router.push(`/snapshots/${body.id}`);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Terjadi kesalahan.");
      setStarting(false);
    }
  }

  const disabled = starting || busy;

  return (
    <section aria-labelledby="new-snapshot" className="space-y-3">
      <div className="space-y-1">
        <h1 id="new-snapshot" className="text-xl font-semibold tracking-tight">
          Buat snapshot
        </h1>
        <p className="text-muted-foreground text-sm text-pretty">
          Jalan di background. Halaman boleh ditutup, progres tetap tersimpan.
        </p>
      </div>
      <form onSubmit={start} className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <label htmlFor="username" className="sr-only">
          Username Instagram
        </label>
        <div className="relative flex-1">
          <span
            aria-hidden
            className="text-muted-foreground pointer-events-none absolute inset-y-0 left-5 flex items-center"
          >
            @
          </span>
          <Input
            id="username"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            placeholder="username"
            autoComplete="off"
            autoCapitalize="none"
            spellCheck={false}
            required
            pattern="@?[A-Za-z0-9._]{1,30}"
            disabled={disabled}
            aria-invalid={Boolean(error) || undefined}
            aria-describedby={error ? "snapshot-error" : busy ? "snapshot-busy" : undefined}
            className="pl-10"
          />
        </div>
        <Button type="submit" size="lg" disabled={disabled} className="sm:w-48">
          {starting ? <Loader2 aria-hidden className="animate-spin" /> : <Camera aria-hidden />}
          Buat snapshot
        </Button>
      </form>
      {apify && (
        <fieldset className="flex flex-col gap-2 sm:flex-row" disabled={disabled}>
          <legend className="sr-only">Sumber data</legend>
          {SOURCES.map((s) => (
            <label
              key={s.value}
              className="has-[:checked]:border-primary has-[:checked]:bg-primary/5 has-[:focus-visible]:ring-primary/25 bg-card flex flex-1 cursor-pointer items-start gap-3 rounded-2xl border p-3 transition-colors has-[:focus-visible]:ring-2"
            >
              <input
                type="radio"
                name="source"
                value={s.value}
                checked={source === s.value}
                onChange={() => setSource(s.value)}
                className="accent-primary mt-1"
              />
              <span className="text-sm">
                <span className="font-medium">{s.label}</span>
                <span className="text-muted-foreground block">{s.hint}</span>
              </span>
            </label>
          ))}
        </fieldset>
      )}
      {busy && !error && (
        <p id="snapshot-busy" className="text-muted-foreground text-sm">
          Tunggu snapshot yang sedang berjalan selesai dulu.
        </p>
      )}
      {error && (
        <p id="snapshot-error" role="alert" className="text-destructive text-sm">
          {error}
        </p>
      )}
    </section>
  );
}
