"use client";

import { BadgeCheck, Copy, Search } from "lucide-react";
import Image from "next/image";
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ToggleGroup, ToggleGroupItem } from "@/components/ui/toggle-group";
import type { IgUser } from "@/lib/instagram";
import { cn } from "@/lib/utils";

const PAGE = 50;

export type UserTab ={ value: string; label: string; empty: string; users: IgUser[] };

function useIndicator(groupRef: React.RefObject<HTMLDivElement | null>, value: string) {
  const [box, setBox] = useState<{ x: number; y: number; w: number; h: number } | null>(null);
  const [ready, setReady] = useState(false);

  useLayoutEffect(() => {
    const group = groupRef.current;
    if (!group) return;
    const measure = () => {
      const el = group.querySelector<HTMLElement>(`[data-tab="${CSS.escape(value)}"]`);
      if (!el) return;
      const g = group.getBoundingClientRect();
      const r = el.getBoundingClientRect();
      setBox({ x: r.left - g.left, y: r.top - g.top, w: r.width, h: r.height });
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(group);
    return () => observer.disconnect();
  }, [groupRef, value]);

  useEffect(() => {
    if (!box || ready) return;
    const frame = requestAnimationFrame(() => setReady(true));
    return () => cancelAnimationFrame(frame);
  }, [box, ready]);

  const style: React.CSSProperties = box
    ? { transform: `translate(${box.x}px, ${box.y}px)`, width: box.w, height: box.h }
    : { opacity: 0 };

  return { style, ready };
}

export function UserTabs({ tabs, label }: { tabs: UserTab[]; label: string }) {
  const [value, setValue] = useState(tabs[0].value);
  const [query, setQuery] = useState("");
  const [limit, setLimit] = useState(PAGE);
  const active = tabs.find((t) => t.value === value) ?? tabs[0];
  const groupRef = useRef<HTMLDivElement>(null);
  const indicator = useIndicator(groupRef, value);

  const list = useMemo(() => {
    const q = query.trim().toLowerCase();
    return q
      ? active.users.filter((u) => u.username.includes(q) || u.fullName.toLowerCase().includes(q))
      : active.users;
  }, [active, query]);

  return (
    <div className="space-y-4">
      <ToggleGroup
        ref={groupRef}
        type="single"
        spacing={1}
        value={value}
        onValueChange={(v) => {
          if (!v) return;
          setValue(v);
          setQuery("");
          setLimit(PAGE);
        }}
        aria-label={label}
        className="bg-secondary relative grid w-full gap-1 rounded-2xl border p-1 sm:rounded-full"
        style={{ gridTemplateColumns: `repeat(${tabs.length}, minmax(0, 1fr))` }}
      >
        <span
          aria-hidden
          style={indicator.style}
          className={cn(
            "bg-primary pointer-events-none absolute top-0 left-0 rounded-xl sm:rounded-full",
            indicator.ready &&
              "transition-[transform,width,height] duration-500 ease-[cubic-bezier(0.16,1,0.3,1)] motion-reduce:transition-none",
          )}
        />
        {tabs.map((t) => (
          <ToggleGroupItem
            key={t.value}
            data-tab={t.value}
            value={t.value}
            className="text-muted-foreground hover:text-foreground data-[state=on]:text-primary-foreground data-[state=on]:hover:text-primary-foreground relative z-10 h-auto min-h-11 w-full flex-col gap-0 rounded-xl px-1 py-1.5 text-xs font-medium whitespace-normal transition-colors duration-300 hover:bg-transparent data-[state=on]:bg-transparent sm:flex-row sm:gap-2 sm:rounded-full sm:px-3 sm:text-sm"
          >
            <span className="text-sm font-semibold tabular-nums">{t.users.length.toLocaleString("id-ID")}</span>
            <span className="leading-tight">{t.label}</span>
          </ToggleGroupItem>
        ))}
      </ToggleGroup>

      {active.users.length > 0 && (
        <div className="relative">
          <Search
            aria-hidden
            className="text-muted-foreground pointer-events-none absolute top-1/2 left-4 size-5 -translate-y-1/2"
          />
          <Input
            type="search"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setLimit(PAGE);
            }}
            placeholder="Cari di daftar ini"
            aria-label={`Cari di ${active.label}`}
            className="pl-12"
          />
        </div>
      )}

      {list.length === 0 ? (
        <p
          key={`${value}-empty`}
          className="text-muted-foreground animate-in fade-in-0 py-6 text-center text-sm duration-300 motion-reduce:animate-none"
        >
          {query ? "Nggak ada yang cocok." : active.empty}
        </p>
      ) : (
        <div
          key={value}
          className="animate-in fade-in-0 slide-in-from-bottom-2 -mx-4 -mb-4 border-t duration-300 motion-reduce:animate-none sm:-mx-6 sm:-mb-6"
        >
          <ul className="divide-y">
            {list.slice(0, limit).map((user) => (
              <UserRow key={user.id} user={user} />
            ))}
          </ul>
          {list.length > limit && (
            <div className="flex flex-col gap-2 border-t p-4 sm:flex-row sm:items-center sm:px-6">
              <p className="text-muted-foreground text-sm sm:mr-auto">
                {limit.toLocaleString("id-ID")} dari {list.length.toLocaleString("id-ID")} akun
              </p>
              <div className="grid grid-cols-2 gap-2 sm:flex">
                <Button variant="outline" className="h-11" onClick={() => setLimit((n) => n + PAGE)}>
                  Muat {Math.min(PAGE, list.length - limit)} lagi
                </Button>
                <Button className="h-11" onClick={() => setLimit(list.length)}>
                  Muat semua
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

function UserRow({ user }: { user: IgUser }) {
  const url = `https://www.instagram.com/${user.username}/`;
  return (
    <li className="hover:bg-secondary/50 has-[a:focus-visible]:bg-secondary/50 relative flex items-center gap-3 px-4 py-3 transition-colors [contain-intrinsic-size:auto_64px] [content-visibility:auto] sm:px-6">
      <Avatar user={user} size={40} />
      <div className="min-w-0 flex-1">
        <a
          href={url}
          target="_blank"
          rel="noopener noreferrer"
          className="flex items-center gap-1 font-medium outline-none after:absolute after:inset-0"
        >
          <span className="truncate">{user.username}</span>
          {user.verified && <BadgeCheck aria-label="Terverifikasi" className="text-primary size-4 shrink-0" />}
          <span className="sr-only">(buka di Instagram)</span>
        </a>
        {user.fullName && <p className="text-muted-foreground truncate text-sm">{user.fullName}</p>}
      </div>
      <Button
        variant="ghost"
        size="icon-lg"
        className="text-muted-foreground relative z-10 sm:size-8"
        title="Salin username"
        onClick={() =>
          navigator.clipboard
            .writeText(user.username)
            .then(() => toast.success(`@${user.username} disalin`))
            .catch(() => toast.error("Gagal menyalin."))
        }
      >
        <Copy aria-hidden />
        <span className="sr-only">Salin @{user.username}</span>
      </Button>
    </li>
  );
}

export function Avatar({ user, size }: { user: Pick<IgUser, "username" | "pic">; size: number }) {
  const [broken, setBroken] = useState(false);
  if (!user.pic || broken) {
    return (
      <span
        aria-hidden
        style={{ width: size, height: size }}
        className="bg-muted text-muted-foreground flex shrink-0 items-center justify-center rounded-full font-semibold uppercase"
      >
        {user.username[0]}
      </span>
    );
  }
  return (
    <Image
      src={user.pic}
      alt=""
      width={size}
      height={size}
      unoptimized
      referrerPolicy="no-referrer"
      loading="lazy"
      onError={() => setBroken(true)}
      className="shrink-0 rounded-full"
      style={{ width: size, height: size }}
    />
  );
}
