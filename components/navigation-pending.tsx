"use client";

import { usePathname } from "next/navigation";
import { useEffect, useState } from "react";

type Pending = { href: string; from: string } | null;

export function PageArea({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const [state, setPending] = useState<Pending>(null);
  if (state && state.from !== pathname) setPending(null);
  const pending = state?.from === pathname ? state : null;

  useEffect(() => {
    function plainClick(event: MouseEvent) {
      return event.button === 0 && !event.metaKey && !event.ctrlKey && !event.shiftKey && !event.altKey;
    }
    function onClick(event: MouseEvent) {
      if (!plainClick(event) || event.defaultPrevented) return;
      const anchor = (event.target as Element).closest?.("a[href]");
      if (!(anchor instanceof HTMLAnchorElement)) return;
      if ((anchor.target && anchor.target !== "_self") || anchor.hasAttribute("download")) return;
      const url = new URL(anchor.href);
      if (url.origin !== location.origin || url.pathname === location.pathname) return;
      setPending({ href: url.pathname, from: location.pathname });
    }
    function ignoreSameUrl(event: MouseEvent) {
      if (!plainClick(event)) return;
      const anchor = (event.target as Element).closest?.("a[href]");
      if (!(anchor instanceof HTMLAnchorElement) || (anchor.target && anchor.target !== "_self")) return;
      const url = new URL(anchor.href);
      if (url.href === location.href && !url.hash) event.preventDefault();
    }
    document.addEventListener("click", ignoreSameUrl, true);
    document.addEventListener("click", onClick);
    return () => {
      document.removeEventListener("click", ignoreSameUrl, true);
      document.removeEventListener("click", onClick);
    };
  }, []);

  return (
    <main
      data-app-scroll-area
      data-nav-pending={pending ? true : undefined}
      className="mx-auto flex w-full max-w-6xl min-w-0 flex-1 flex-col px-4 pt-6 pb-12 sm:px-6 sm:pt-8"
    >
      {children}
    </main>
  );
}
