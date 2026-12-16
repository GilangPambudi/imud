import { redirect } from "next/navigation";
import { allowedUser } from "@/auth";
import { CookieUpload } from "@/components/cookie-upload";
import { getCookieInfo, type CookieSlot } from "@/lib/cookie-store";
import { formatDate } from "@/lib/format";

const SLOTS: { slot: CookieSlot; title: string; note: string }[] = [
  { slot: 1, title: "Akun utama", note: "Dipakai pertama untuk tiap snapshot." },
  {
    slot: 2,
    title: "Akun cadangan",
    note: "Opsional. Dipakai kalau akun utama berhenti sebelum daftarnya lengkap. Akun ini harus follow akun yang dicek.",
  },
];

export default async function CookiePage() {
  if (!(await allowedUser())) redirect("/");

  let configError: string | null = null;
  let infos: Awaited<ReturnType<typeof getCookieInfo>>[] = [];
  try {
    infos = await Promise.all(SLOTS.map((s) => getCookieInfo(s.slot)));
  } catch (e) {
    configError = e instanceof Error ? e.message : "Konfigurasi cookie bermasalah.";
  }

  return (
    <div className="flex w-full flex-col gap-6">
      <div className="space-y-1">
        <h1 className="text-xl font-semibold tracking-tight">Cookie Instagram</h1>
        <p className="text-muted-foreground text-sm text-pretty">
          Dipakai buat narik followers dan following. Kalau snapshot gagal karena session ditolak, ganti cookie di sini.
        </p>
      </div>

      {configError ? (
        <p role="alert" className="border-destructive bg-destructive/10 text-destructive rounded-2xl border p-4 text-sm">
          {configError}
        </p>
      ) : (
        <div className="grid items-start gap-6 lg:grid-cols-2">
          {SLOTS.map(({ slot, title, note }, i) => {
            const info = infos[i];
            return (
              <section key={slot} aria-labelledby={`cookie-${slot}`} className="bg-card rounded-2xl border">
                <div className="space-y-1 p-4 sm:px-6">
                  <h2 id={`cookie-${slot}`} className="font-semibold">
                    {title}
                  </h2>
                  <p className="text-muted-foreground text-sm text-pretty">{note}</p>
                </div>
                {!info?.exists ? (
                  <p className="text-muted-foreground border-t p-4 text-sm sm:px-6">Belum ada file cookie.</p>
                ) : (
                  <dl className="divide-y border-t text-sm">
                    <Row label="Akun (user ID)" value={info.account ?? "Nggak diketahui"} />
                    <Row label="Session" value={info.hasSession ? "Ada" : "Nggak ada"} danger={!info.hasSession} />
                    <Row
                      label="Session berlaku sampai"
                      value={info.sessionExpires ? formatDate(info.sessionExpires) : "Nggak tercatat"}
                    />
                    <Row label="Diperbarui" value={formatDate(info.updatedAt)} />
                  </dl>
                )}
                <div className="border-t p-4 sm:p-6">
                  <CookieUpload slot={slot} />
                </div>
              </section>
            );
          })}
        </div>
      )}

      <p className="text-muted-foreground text-xs text-pretty">
        Tanggal kedaluwarsa di file cuma perkiraan. Instagram bisa mematikan session lebih awal, misalnya kalau akun
        di-logout atau login ulang dari browser.
      </p>
    </div>
  );
}

function Row({ label, value, danger }: { label: string; value: string; danger?: boolean }) {
  return (
    <div className="flex flex-col gap-0.5 px-4 py-3 sm:flex-row sm:justify-between sm:gap-4 sm:px-6">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className={danger ? "text-destructive font-medium" : "font-medium tabular-nums"}>{value}</dd>
    </div>
  );
}
