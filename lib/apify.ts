import { IgError, type IgUser } from "./instagram";

const API = "https://api.apify.com/v2";
const ACTOR = "scraping_solutions~instagram-scraper-followers-following-no-cookies";
const DONE = new Set(["SUCCEEDED", "FAILED", "ABORTED", "TIMED-OUT"]);

export function apifyEnabled() {
  return Boolean(process.env.APIFY_TOKEN?.trim());
}

async function call(path: string, init?: RequestInit) {
  const res = await fetch(`${API}${path}`, {
    ...init,
    headers: {
      Authorization: `Bearer ${process.env.APIFY_TOKEN?.trim()}`,
      "Content-Type": "application/json",
      ...init?.headers,
    },
    cache: "no-store",
  });
  const body = await res.json().catch(() => null);
  if (!res.ok) {
    const message = body?.error?.message ?? `HTTP ${res.status}`;
    throw new IgError(`Apify menolak request: ${message}`, "unknown");
  }
  return body;
}

export async function apifyList(
  username: string,
  kind: "followers" | "following",
  expected: number,
  report: (note: string) => Promise<unknown>,
): Promise<IgUser[]> {
  const started = await call(`/acts/${ACTOR}/runs`, {
    method: "POST",
    body: JSON.stringify({
      Account: [username],
      dataToScrape: kind === "followers" ? "Followers" : "Followings",
      resultsLimit: Math.max(25, expected + 200),
    }),
  });
  const runId: string = started.data.id;

  let status: string = started.data.status;
  let statusMessage = "";
  while (!DONE.has(status)) {
    await report(`Apify menarik ${kind} (${status.toLowerCase()})`);
    const run = await call(`/actor-runs/${runId}?waitForFinish=60`);
    status = run.data.status;
    statusMessage = String(run.data.statusMessage ?? "");
  }
  if (status !== "SUCCEEDED") {
    throw new IgError(`Run Apify untuk ${kind} berakhir ${status}.`, "unknown");
  }

  const items: Record<string, unknown>[] = await call(`/actor-runs/${runId}/dataset/items?clean=1&format=json`);
  const users = new Map<string, IgUser>();
  for (const item of items) {
    if (!item.id || !item.username) continue;
    users.set(String(item.id), {
      id: String(item.id),
      username: String(item.username),
      fullName: String(item.full_name ?? ""),
      pic: String(item.profile_pic_url ?? ""),
      verified: Boolean(item.is_verified),
    });
  }
  if (users.size === 0 && expected > 0) {
    if (/limit/i.test(statusMessage)) {
      throw new IgError(`Kuota harian Apify habis saat menarik ${kind}: ${statusMessage}`, "rate_limit");
    }
    throw new IgError(`Apify nggak dapat ${kind} sama sekali. Pastikan akunnya sedang publik.`, "private");
  }
  return [...users.values()];
}
