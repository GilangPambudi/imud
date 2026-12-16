import { allowedUser } from "@/auth";
import { saveCookies } from "@/lib/cookie-store";

export const dynamic = "force-dynamic";

const MAX_BYTES = 64 * 1024;

export async function POST(req: Request) {
  if (!(await allowedUser())) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }
  const { text, slot } = (await req.json().catch(() => ({}))) as { text?: unknown; slot?: unknown };
  if (typeof text !== "string" || !text.trim() || text.length > MAX_BYTES || (slot !== 1 && slot !== 2)) {
    return Response.json({ error: "Isi file cookie kosong atau terlalu besar." }, { status: 400 });
  }
  try {
    await saveCookies(slot, text);
    return Response.json({ ok: true });
  } catch (error) {
    return Response.json(
      { error: error instanceof Error ? error.message : "Gagal menyimpan cookie." },
      { status: 400 },
    );
  }
}
