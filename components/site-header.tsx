import { Cookie, LogOut } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { allowedUser, signOut } from "@/auth";
import { HeaderShell } from "@/components/header-shell";
import { ThemeToggle } from "@/components/theme-toggle";
import { Button } from "@/components/ui/button";

export async function SiteHeader() {
  const user = await allowedUser();
  return (
    <HeaderShell>
      <Link href="/" className="rounded-full text-xl font-bold tracking-tight">
        imud<span className="text-primary">.</span>
      </Link>
      <div className="flex items-center gap-1">
        {user && (
          <Button asChild variant="ghost" size="icon-lg" title="Cookie Instagram">
            <Link href="/cookie">
              <Cookie aria-hidden />
              <span className="sr-only">Cookie Instagram</span>
            </Link>
          </Button>
        )}
        <ThemeToggle />
        {user && (
          <form
            action={async () => {
              "use server";
              await signOut({ redirectTo: "/" });
            }}
          >
            <Button variant="ghost" type="submit" className="h-10 gap-2 px-2 sm:px-3">
              {user.image && (
                <Image
                  src={user.image}
                  alt=""
                  width={24}
                  height={24}
                  unoptimized
                  className="size-6 rounded-full"
                />
              )}
              <span className="hidden max-w-32 truncate sm:inline">{user.name}</span>
              <LogOut aria-hidden className="text-muted-foreground" />
              <span className="sr-only">Keluar</span>
            </Button>
          </form>
        )}
      </div>
    </HeaderShell>
  );
}
