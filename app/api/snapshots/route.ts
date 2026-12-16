import { allowedUser } from "@/auth";
import { SnapshotBusyError, startSnapshot } from "@/lib/snapshots";

export const dynamic = "force-dynamic";

export async function POST(req: Request) {
  if (!(await allowedUser())) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }

  const { username, source } = (await req.json().catch(() => ({}))) as { username?: unknown; source?: unknown };
  const handle = String(username ?? "").trim().replace(/^@/, "").toLowerCase();
  if (!/^[a-z0-9._]{1,30}$/.test(handle) || (source !== "session" && source !== "apify")) {
    return Response.json({ error: "Username nggak valid." }, { status: 400 });
  }

  try {
    const id = await startSnapshot(handle, source);
    return Response.json({ id }, { status: 202 });
  } catch (error) {
    if (error instanceof SnapshotBusyError) {
      return Response.json({ error: error.message }, { status: 409 });
    }
    console.error(error);
    return Response.json({ error: "Database nggak bisa dibuka." }, { status: 500 });
  }
}
