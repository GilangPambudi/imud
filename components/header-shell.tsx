"use client";

import { useEffect, useState } from "react";
import { cn } from "@/lib/utils";

export function HeaderShell({ children }: { children: React.ReactNode }) {
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 10);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  return (
    <header className="sticky top-3 z-40 mx-auto w-full max-w-6xl px-4 sm:top-4 sm:px-6">
      <div
        className={cn(
          "flex h-14 items-center justify-between gap-3 rounded-full border pr-2 pl-5 transition-[background-color,border-color,box-shadow] duration-500 ease-in-out motion-reduce:transition-none sm:pl-6",
          scrolled
            ? "bg-card/80 border-border shadow-lg shadow-black/5 backdrop-blur-md"
            : "bg-card/50 border-transparent backdrop-blur-sm",
        )}
      >
        {children}
      </div>
    </header>
  );
}
