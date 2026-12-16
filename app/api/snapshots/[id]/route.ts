import { allowedUser } from "@/auth";
import { completeSnapshot, getSnapshotStatus, setArchived, SnapshotBusyError } from "@/lib/snapshots";

export const dynamic = "force-dynamic";

export async function GET(_req: Request, { params }: { params: Promise<{ id: string }> }) {
  if (!(await allowedUser())) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }
  const id = Number((await params).id);
  const status = Number.isSafeInteger(id) && id > 0 ? await getSnapshotStatus(id) : null;
  if (!status) return Response.json({ error: "not found" }, { status: 404 });
  return Response.json(status, { headers: { "Cache-Control": "no-store" } });
}

export async function POST(_req: Request, { params }: { params: Promise<{ id: string }> }) {
  if (!(await allowedUser())) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }
  const id = Number((await params).id);
  if (!Number.isSafeInteger(id) || id < 1) {
    return Response.json({ error: "Request nggak valid." }, { status: 400 });
  }
  try {
    await completeSnapshot(id);
    return Response.json({ ok: true }, { status: 202 });
  } catch (error) {
    if (error instanceof SnapshotBusyError) {
      return Response.json({ error: error.message }, { status: 409 });
    }
    console.error(error);
    return Response.json({ error: "Database nggak bisa dibuka." }, { status: 500 });
  }
}

export async function PATCH(req: Request, { params }: { params: Promise<{ id: string }> }) {
  if (!(await allowedUser())) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }
  const id = Number((await params).id);
  const { archived } = (await req.json().catch(() => ({}))) as { archived?: unknown };
  if (!Number.isSafeInteger(id) || id < 1 || typeof archived !== "boolean") {
    return Response.json({ error: "Request nggak valid." }, { status: 400 });
  }
  if (!(await setArchived(id, archived))) {
    return Response.json({ error: "Snapshot nggak ada atau masih berjalan." }, { status: 409 });
  }
  return Response.json({ ok: true });
}
