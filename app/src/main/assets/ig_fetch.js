(() => {
  const APP_ID = "936619743392459";
  const PAGE_SIZE = 12;
  const COMPLETE_RATIO = 0.98;
  const SEARCH_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789_.";
  const MAX_PREFIX = 2;
  const MAX_SEARCHES = 80;
  const cancelled = new Set();
  let running = null;

  class IgError extends Error {
    constructor(code, message) {
      super(message);
      this.code = code;
    }
  }

  const bridge = () => window.ImudBridge;
  const waiters = new Map();
  let waitSeq = 0;
  window.imudWake = (token) => {
    const resolve = waiters.get(token);
    waiters.delete(token);
    resolve?.();
  };
  const tick = (ms) =>
    new Promise((resolve) => {
      if (typeof bridge()?.wait !== "function") return setTimeout(resolve, ms);
      const token = String(++waitSeq);
      waiters.set(token, resolve);
      bridge().wait(token, Math.round(ms));
    });
  const isComplete = (fetched, expected) => expected > 0 && fetched >= Math.ceil(expected * COMPLETE_RATIO);

  const decodeHtml = (v) =>
    v.replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#039;|&#x27;/g, "'").replace(/&lt;/g, "<").replace(/&gt;/g, ">");

  const meta = (html, property) => {
    const m = html.match(new RegExp(`<meta[^>]+(?:property|name)="${property}"[^>]+content="([^"]*)"`, "i"));
    return m ? decodeHtml(m[1]) : "";
  };

  const parseCount = (raw) => {
    const m = raw.trim().match(/^([\d.,]+)\s*(rb|jt|k|m|b)?$/i);
    if (!m) return 0;
    const suffix = m[2]?.toLowerCase();
    if (!suffix) return Number(m[1].replace(/[.,]/g, ""));
    const scale = { k: 1e3, rb: 1e3, m: 1e6, jt: 1e6, b: 1e9 }[suffix] ?? 1;
    return Math.round(Number(m[1].replace(",", ".")) * scale);
  };

  const parseProfileHtml = (html, username) => {
    const id = (html.match(/"profile_id":"(\d+)"/) ?? html.match(/"page_id":"profilePage_(\d+)"/))?.[1];
    if (!id) return null;
    const counts = meta(html, "og:description").match(/^([\d.,]+\s*(?:rb|jt|k|m|b)?)\s+\S+,\s*([\d.,]+\s*(?:rb|jt|k|m|b)?)\s/i);
    return {
      userId: id,
      username,
      fullName: meta(html, "og:title").match(/^(.*?)\s*\(@/)?.[1] ?? "",
      followers: counts ? parseCount(counts[1]) : 0,
      following: counts ? parseCount(counts[2]) : 0,
      isVerified: /"is_verified":true/.test(html),
      isPrivate: /"is_private":true/.test(html),
      picUrl: meta(html, "og:image"),
    };
  };

  function makeJob(job) {
    const state = { rests: 0, phase: "profile", fetched: 0, total: 0 };

    const check = () => {
      if (cancelled.has(job.jobId)) throw new IgError("cancelled", "Dibatalkan.");
    };

    const sleep = async (ms, onTick) => {
      const end = Date.now() + ms;
      while (Date.now() < end) {
        check();
        onTick?.(end - Date.now());
        await tick(Math.max(0, Math.min(1000, end - Date.now())));
      }
      check();
    };

    const pause = () => sleep(job.pauseMinMs + Math.random() * (job.pauseMaxMs - job.pauseMinMs));

    const progress = (extra = {}) =>
      bridge().onProgress(job.jobId, JSON.stringify({ phase: state.phase, fetched: state.fetched, total: state.total, ...extra }));

    const get = async (path) => {
      for (;;) {
        check();
        let res, text;
        try {
          res = await fetch(path, {
            headers: { "X-IG-App-ID": APP_ID, "X-Requested-With": "XMLHttpRequest" },
            credentials: "include",
          });
          text = await res.text();
        } catch (e) {
          throw new IgError("network", String(e?.message ?? e));
        }
        check();
        if (/\/challenge/.test(res.url)) throw new IgError("checkpoint", "Instagram minta verifikasi.");
        if (/\/accounts\/login/.test(res.url)) throw new IgError("not_logged_in", "Session Instagram ditolak, login ulang.");
        if (res.status !== 429) return { status: res.status, text };
        if (state.rests >= job.maxRests) throw new IgError("rate_limited", "Instagram membatasi request (429). Coba lagi nanti.");
        state.rests += 1;
        await sleep(job.restMs, (left) => progress({ phase: "rest", restLeftMs: left }));
      }
    };

    const listRequest = async (userId, kind, params) => {
      const query = new URLSearchParams(params);
      if (kind === "followers") query.set("search_surface", "follow_list_page");
      const res = await get(`/api/v1/friendships/${userId}/${kind}/?${query}`);
      let body;
      try {
        body = JSON.parse(res.text);
      } catch {
        throw new IgError("not_logged_in", "Instagram balas halaman web, bukan data. Session kemungkinan nggak dianggap login.");
      }
      if (res.status === 400 || res.status === 401 || res.status === 403) {
        throw new IgError("private", "Daftar nggak bisa dibuka. Akun private dan belum di-follow?");
      }
      if (res.status !== 200 || body.status === "fail") throw new IgError("unknown", String(body.message ?? `HTTP ${res.status}`));
      return body;
    };

    const collect = (ids, kind, body) => {
      const fresh = [];
      for (const u of body.users ?? []) {
        const id = String(u.pk);
        if (ids.has(id)) continue;
        ids.add(id);
        fresh.push({
          id,
          username: String(u.username),
          fullName: String(u.full_name ?? ""),
          isVerified: Boolean(u.is_verified),
          picUrl: String(u.profile_pic_url ?? ""),
        });
      }
      if (fresh.length) bridge().onPage(job.jobId, kind, JSON.stringify(fresh));
      state.fetched = ids.size;
    };

    const fillBySearch = async (userId, kind, expected, ids) => {
      if (expected <= 0 || isComplete(ids.size, expected)) return;
      const queue = [...SEARCH_CHARS];
      let searches = 0;
      while (queue.length > 0 && !isComplete(ids.size, expected) && searches++ < MAX_SEARCHES) {
        const prefix = queue.shift();
        await pause();
        let body;
        try {
          body = await listRequest(userId, kind, { query: prefix });
        } catch (e) {
          if (["not_logged_in", "checkpoint", "cancelled"].includes(e.code)) throw e;
          break;
        }
        collect(ids, kind, body);
        if ((body.has_more === true || body.next_max_id) && prefix.length < MAX_PREFIX) {
          queue.unshift(...[...SEARCH_CHARS].map((c) => prefix + c));
        }
        state.phase = "search";
        progress();
      }
    };

    const getList = async (userId, kind, expected, seed) => {
      const ids = new Set(seed ?? []);
      Object.assign(state, { phase: kind, fetched: ids.size, total: expected });
      progress();
      if (!seed) {
        let maxId;
        do {
          const body = await listRequest(userId, kind, { count: String(PAGE_SIZE), ...(maxId ? { max_id: maxId } : {}) });
          collect(ids, kind, body);
          progress();
          maxId = body.next_max_id ? String(body.next_max_id) : undefined;
          if (maxId) await pause();
        } while (maxId);
      }
      await fillBySearch(userId, kind, expected, ids);
      return ids.size;
    };

    const resolveUsername = async () => {
      if (job.username) return job.username;
      let name;
      try {
        const res = await fetch(`/api/v1/users/${encodeURIComponent(job.userId ?? "")}/info/`, {
          headers: { "X-IG-App-ID": APP_ID, "X-Requested-With": "XMLHttpRequest" },
          credentials: "include",
        });
        name = JSON.parse(await res.text()).user?.username;
      } catch {}
      check();
      if (!name) throw new IgError("username_unknown", "Username akun login nggak ketemu.");
      return String(name);
    };

    return async () => {
      progress();
      const username = await resolveUsername();
      const res = await get(`/${encodeURIComponent(username)}/`);
      const profile = res.status === 404 ? null : parseProfileHtml(res.text, username);
      if (!profile) throw new IgError("not_found", "Akun nggak ditemukan.");
      bridge().onProfile(job.jobId, JSON.stringify(profile));
      const followersFetched = await getList(profile.userId, "followers", profile.followers, job.resume?.followers);
      const followingFetched = await getList(profile.userId, "following", profile.following, job.resume?.following);
      bridge().onDone(
        job.jobId,
        JSON.stringify({
          followersFetched,
          followingFetched,
          followersTotal: profile.followers,
          followingTotal: profile.following,
          complete: isComplete(followersFetched, profile.followers) && isComplete(followingFetched, profile.following),
        }),
      );
    };
  }

  window.imudRun = (jobJson) => {
    let job;
    try {
      job = { restMs: 72000, maxRests: 3, pauseMinMs: 2500, pauseMaxMs: 4000, ...JSON.parse(jobJson) };
    } catch (e) {
      bridge().onError("", "unknown", "Job JSON tidak valid.");
      return;
    }
    if (running) {
      bridge().onError(job.jobId, "unknown", `Job ${running} masih berjalan.`);
      return;
    }
    running = job.jobId;
    makeJob(job)()
      .catch((e) => bridge().onError(job.jobId, e instanceof IgError ? e.code : "unknown", String(e?.message ?? e)))
      .finally(() => {
        running = null;
        cancelled.delete(job.jobId);
      });
  };

  window.imudCancel = (jobId) => {
    if (running === jobId) cancelled.add(jobId);
  };
})();
