import { existsSync, readFileSync } from "node:fs";
import { chromium, type Page } from "playwright-core";

export type IgUser = {
  id: string;
  username: string;
  fullName: string;
  pic: string;
  verified: boolean;
};

export type IgProfile = IgUser & {
  followers: number;
  following: number;
};

export class IgError extends Error {
  code: "session" | "rate_limit" | "not_found" | "private" | "browser" | "unknown";
  constructor(message: string, code: IgError["code"]) {
    super(message);
    this.code = code;
  }
}

type Cookie = {
  name: string;
  value: string;
  domain: string;
  path: string;
  expires: number;
  httpOnly: boolean;
  secure: boolean;
};

const ORIGIN = "https://www.instagram.com";
const APP_ID = "936619743392459";
const PAGE_SIZE = 12;
const COMPLETE_RATIO = 0.98;
const SEARCH_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789_.";
const MAX_PREFIX = 2;

export function parseCookiesTxt(text: string): Cookie[] {
  const cookies: Cookie[] = [];
  for (const raw of text.split(/\r?\n/)) {
    const httpOnly = raw.startsWith("#HttpOnly_");
    const line = httpOnly ? raw.slice("#HttpOnly_".length) : raw;
    if (!line.trim() || line.startsWith("#")) continue;
    const fields = line.split("\t");
    if (fields.length < 7) continue;
    const [domain, , path, secure, expires, name, value] = fields;
    if (!domain.replace(/^\./, "").endsWith("instagram.com")) continue;
    cookies.push({
      name,
      value: value.trim(),
      domain,
      path: path || "/",
      expires: Number(expires) > 0 ? Number(expires) : -1,
      httpOnly,
      secure: secure.toUpperCase() === "TRUE",
    });
  }
  return cookies;
}

export function cookieFile(slot: 1 | 2) {
  const file = process.env.IG_COOKIES_FILE?.trim();
  if (!file) return undefined;
  return slot === 1 ? file : file.replace(/(\.txt)?$/, "-2.txt");
}

export function hasCookieSlot(slot: 1 | 2) {
  const file = cookieFile(slot);
  return Boolean(file && existsSync(file));
}

function loadCookies(slot: 1 | 2): Cookie[] {
  const file = cookieFile(slot);
  let cookies: Cookie[] = [];
  if (file) {
    try {
      cookies = parseCookiesTxt(readFileSync(file, "utf8"));
    } catch {
      throw new IgError(`File cookie ${file} nggak bisa dibaca.`, "session");
    }
  } else if (process.env.IG_SESSIONID?.trim()) {
    cookies.push({
      name: "sessionid",
      value: process.env.IG_SESSIONID.trim(),
      domain: ".instagram.com",
      path: "/",
      expires: -1,
      httpOnly: true,
      secure: true,
    });
  }
  if (!cookies.some((c) => c.name === "sessionid" && c.value)) {
    throw new IgError("Cookie sessionid Instagram belum ada.", "session");
  }
  return cookies;
}

export async function withInstagram<T>(fn: (page: Page) => Promise<T>, slot: 1 | 2 = 1): Promise<T> {
  const cookies = loadCookies(slot);
  const executablePath = process.env.CHROME_PATH?.trim();
  let browser;
  try {
    browser = await chromium.launch({
      headless: true,
      ...(executablePath ? { executablePath } : { channel: "chrome" }),
    });
  } catch (error) {
    console.error(error);
    throw new IgError("Chrome nggak bisa dijalankan. Cek CHROME_PATH.", "browser");
  }
  try {
    const context = await browser.newContext({
      userAgent: `Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${browser.version()} Safari/537.36`,
      locale: "id-ID",
      timezoneId: "Asia/Jakarta",
    });
    await context.addCookies(cookies);
    const page = await context.newPage();
    await page.route("**/*", (route) =>
      ["image", "media", "font"].includes(route.request().resourceType())
        ? route.abort()
        : route.continue(),
    );
    await page.goto(`${ORIGIN}/`, { waitUntil: "domcontentloaded", timeout: 30_000 });
    if (/\/(accounts\/login|challenge)/.test(page.url())) {
      throw new IgError("Session Instagram ditolak, login ulang lalu ekspor cookie baru.", "session");
    }
    return await fn(page);
  } finally {
    await browser.close();
  }
}

async function pageGet(page: Page, path: string) {
  return page.evaluate(
    async ({ path, appId }) => {
      const res = await fetch(path, {
        headers: { "X-IG-App-ID": appId, "X-Requested-With": "XMLHttpRequest" },
        credentials: "include",
      });
      return { status: res.status, url: res.url, text: await res.text() };
    },
    { path, appId: APP_ID },
  );
}

function checkStatus(status: number, url: string) {
  if (status === 429) {
    throw new IgError("Instagram membatasi request (429). Coba lagi nanti.", "rate_limit");
  }
  if (/\/(accounts\/login|challenge)/.test(url)) {
    throw new IgError("Session Instagram ditolak, login ulang lalu ekspor cookie baru.", "session");
  }
}

function decodeHtml(value: string) {
  return value
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#039;|&#x27;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">");
}

function meta(html: string, property: string) {
  const re = new RegExp(`<meta[^>]+(?:property|name)="${property}"[^>]+content="([^"]*)"`, "i");
  const match = html.match(re);
  return match ? decodeHtml(match[1]) : "";
}

export function parseCount(raw: string) {
  const match = raw.trim().match(/^([\d.,]+)\s*(rb|jt|k|m|b)?$/i);
  if (!match) return 0;
  const suffix = match[2]?.toLowerCase();
  if (!suffix) return Number(match[1].replace(/[.,]/g, ""));
  const scale = { k: 1e3, rb: 1e3, m: 1e6, jt: 1e6, b: 1e9 }[suffix] ?? 1;
  return Math.round(Number(match[1].replace(",", ".")) * scale);
}

export function parseProfileHtml(html: string, username: string): IgProfile | null {
  const id = (html.match(/"profile_id":"(\d+)"/) ?? html.match(/"page_id":"profilePage_(\d+)"/))?.[1];
  if (!id) return null;
  const title = meta(html, "og:title");
  const counts = meta(html, "og:description").match(/^([\d.,]+\s*(?:rb|jt|k|m|b)?)\s+\S+,\s*([\d.,]+\s*(?:rb|jt|k|m|b)?)\s/i);
  return {
    id,
    username,
    fullName: title.match(/^(.*?)\s*\(@/)?.[1] ?? "",
    pic: meta(html, "og:image"),
    verified: /"is_verified":true/.test(html),
    followers: counts ? parseCount(counts[1]) : 0,
    following: counts ? parseCount(counts[2]) : 0,
  };
}

export async function getProfile(page: Page, username: string): Promise<IgProfile> {
  const res = await pageGet(page, `/${encodeURIComponent(username)}/`);
  checkStatus(res.status, res.url);
  const profile = res.status === 404 ? null : parseProfileHtml(res.text, username);
  if (!profile) throw new IgError("Akun nggak ditemukan.", "not_found");
  return profile;
}

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

export function isComplete(fetched: number, expected: number) {
  return expected > 0 && fetched >= Math.floor(expected * COMPLETE_RATIO);
}

const pause = () => sleep(2500 + Math.random() * 1500);

async function listRequest(page: Page, userId: string, kind: "followers" | "following", params: Record<string, string>) {
  const query = new URLSearchParams(params);
  if (kind === "followers") query.set("search_surface", "follow_list_page");
  const res = await pageGet(page, `/api/v1/friendships/${userId}/${kind}/?${query}`);
  checkStatus(res.status, res.url);

  let body: Record<string, unknown>;
  try {
    body = JSON.parse(res.text);
  } catch {
    throw new IgError("Instagram balas halaman web, bukan data. Session kemungkinan nggak dianggap login.", "session");
  }
  if (res.status === 400 || res.status === 401 || res.status === 403) {
    throw new IgError("Daftar nggak bisa dibuka. Akun private dan belum di-follow akun session?", "private");
  }
  if (res.status !== 200 || body.status === "fail") {
    throw new IgError(String(body.message ?? `HTTP ${res.status}`), "unknown");
  }
  return body;
}

function collect(users: Map<string, IgUser>, body: Record<string, unknown>) {
  for (const u of (body.users as Record<string, unknown>[]) ?? []) {
    users.set(String(u.pk), {
      id: String(u.pk),
      username: String(u.username),
      fullName: String(u.full_name ?? ""),
      pic: String(u.profile_pic_url ?? ""),
      verified: Boolean(u.is_verified),
    });
  }
}

type Report = (count: number, note: string) => Promise<unknown>;

export async function getList(
  page: Page,
  userId: string,
  kind: "followers" | "following",
  expected: number,
  report: Report,
  seed: IgUser[] = [],
): Promise<{ users: IgUser[]; complete: boolean }> {
  const users = new Map(seed.map((u) => [u.id, u] as const));
  let maxId: string | undefined;
  do {
    const body = await listRequest(page, userId, kind, {
      count: String(PAGE_SIZE),
      ...(maxId ? { max_id: maxId } : {}),
    });
    collect(users, body);
    await report(users.size, `Menarik ${kind}`);
    maxId = body.next_max_id ? String(body.next_max_id) : undefined;
    if (maxId) await pause();
  } while (maxId);

  return fillBySearch(page, userId, kind, expected, users, report);
}

export async function fillBySearch(
  page: Page,
  userId: string,
  kind: "followers" | "following",
  expected: number,
  users: Map<string, IgUser>,
  report: Report,
): Promise<{ users: IgUser[]; complete: boolean }> {
  if (expected > 0 && users.size < expected) {
    const queue = [...SEARCH_CHARS];
    let done = 0;
    while (queue.length > 0 && users.size < expected) {
      const prefix = queue.shift()!;
      await pause();
      let body: Record<string, unknown>;
      try {
        body = await listRequest(page, userId, kind, { query: prefix });
      } catch (error) {
        if (error instanceof IgError && error.code === "session") throw error;
        await report(users.size, `Pencarian ${kind} dihentikan: ${error instanceof Error ? error.message : "gagal"}`);
        break;
      }
      collect(users, body);
      if ((body.has_more === true || body.next_max_id) && prefix.length < MAX_PREFIX) {
        queue.unshift(...[...SEARCH_CHARS].map((c) => prefix + c));
      }
      done += 1;
      await report(users.size, `Mencari ${kind} berawalan "${prefix}" (${done} pencarian)`);
    }
  }

  return { users: [...users.values()], complete: isComplete(users.size, expected) };
}
