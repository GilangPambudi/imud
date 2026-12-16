import { readFile, rename, stat, writeFile } from "node:fs/promises";
import { cookieFile, parseCookiesTxt } from "./instagram";

export type CookieSlot = 1 | 2;

function fileFor(slot: CookieSlot) {
  const file = cookieFile(slot);
  if (!file) throw new Error("IG_COOKIES_FILE belum diisi di .env.local.");
  return file;
}

export async function getCookieInfo(slot: CookieSlot) {
  const file = fileFor(slot);
  try {
    const [text, info] = await Promise.all([readFile(file, "utf8"), stat(file)]);
    const cookies = parseCookiesTxt(text);
    const session = cookies.find((c) => c.name === "sessionid");
    return {
      exists: true as const,
      updatedAt: info.mtime,
      count: cookies.length,
      account: cookies.find((c) => c.name === "ds_user_id")?.value ?? null,
      hasSession: Boolean(session?.value),
      sessionExpires: session && session.expires > 0 ? new Date(session.expires * 1000) : null,
    };
  } catch {
    return { exists: false as const };
  }
}

export async function saveCookies(slot: CookieSlot, text: string) {
  const cookies = parseCookiesTxt(text);
  if (!cookies.some((c) => c.name === "sessionid" && c.value)) {
    throw new Error("File ini nggak punya cookie sessionid Instagram. Pastikan diekspor saat sedang login.");
  }
  const file = fileFor(slot);
  const tmp = `${file}.tmp`;
  await writeFile(tmp, text, { mode: 0o600 });
  await rename(tmp, file);
}
