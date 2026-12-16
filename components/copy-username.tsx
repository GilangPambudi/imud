"use client";

import { Copy } from "lucide-react";
import { toast } from "sonner";

export function CopyUsername({ username }: { username: string }) {
  return (
    <button
      type="button"
      title="Salin username"
      onClick={() =>
        navigator.clipboard
          .writeText(username)
          .then(() => toast.success(`@${username} disalin`))
          .catch(() => toast.error("Gagal menyalin."))
      }
      className="group hover:text-primary focus-visible:ring-primary/40 -mx-1 inline-flex min-w-0 items-center gap-1.5 rounded-md px-1 text-left transition-colors outline-none focus-visible:ring-2"
    >
      <span className="truncate">@{username}</span>
      <Copy
        aria-hidden
        className="text-muted-foreground size-4 shrink-0 opacity-0 transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100"
      />
      <span className="sr-only">(salin)</span>
    </button>
  );
}
