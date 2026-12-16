const STATES = {
  running: { label: "Berjalan", dot: "bg-primary animate-pulse motion-reduce:animate-none" },
  failed: { label: "Gagal", dot: "bg-destructive" },
  incomplete: { label: "Tidak lengkap", dot: "bg-amber-500" },
};

export function StatusDot({ status, complete }: { status: "running" | "done" | "failed"; complete: boolean }) {
  const state = status === "done" ? (complete ? null : STATES.incomplete) : STATES[status];
  if (!state) return null;
  return (
    <span className="inline-flex items-center gap-1.5">
      <span aria-hidden className={`size-2 rounded-full ${state.dot}`} />
      {state.label}
    </span>
  );
}
