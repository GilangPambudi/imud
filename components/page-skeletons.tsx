import { Skeleton } from "@/components/ui/skeleton";

function UserRows({ count, trailing }: { count: number; trailing?: boolean }) {
  return (
    <div className="divide-y border-t">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="flex items-center gap-3 px-4 py-3 sm:px-6">
          <Skeleton className="size-10 shrink-0 rounded-full" />
          <div className="flex-1 space-y-2">
            <Skeleton className="h-4 w-36" />
            <Skeleton className="h-3.5 w-24" />
          </div>
          {trailing && <Skeleton className="hidden h-4 w-40 sm:block" />}
          <Skeleton className="size-8 shrink-0 rounded-full" />
        </div>
      ))}
    </div>
  );
}

export function HomeSkeleton() {
  return (
    <div data-page-loading aria-busy="true" aria-label="Memuat" className="flex flex-col gap-6">
      <div className="space-y-3">
        <div className="space-y-2">
          <Skeleton className="h-7 w-44" />
          <Skeleton className="h-4 w-72 max-w-full" />
        </div>
        <div className="flex flex-col gap-3 sm:flex-row">
          <Skeleton className="h-12 flex-1 rounded-full" />
          <Skeleton className="h-12 rounded-full sm:w-48" />
        </div>
      </div>
      <div className="bg-card overflow-hidden rounded-2xl border">
        <div className="p-4 sm:px-6">
          <Skeleton className="h-5 w-40" />
        </div>
        <UserRows count={5} trailing />
      </div>
    </div>
  );
}

export function SnapshotSkeleton() {
  return (
    <div
      data-page-loading
      aria-busy="true"
      aria-label="Memuat"
      className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]"
    >
      <div className="bg-card flex flex-col gap-5 rounded-2xl border p-4 sm:p-6 lg:order-2">
        <Skeleton className="h-6 w-36 rounded-full" />
        <div className="flex items-center gap-4">
          <Skeleton className="size-16 shrink-0 rounded-full" />
          <div className="flex-1 space-y-2">
            <Skeleton className="h-6 w-36" />
            <Skeleton className="h-4 w-24" />
          </div>
        </div>
        <Skeleton className="h-4 w-48" />
        <div className="grid grid-cols-2 divide-x rounded-2xl border">
          {[0, 1].map((i) => (
            <div key={i} className="space-y-2 p-4">
              <Skeleton className="h-3 w-16" />
              <Skeleton className="h-6 w-12" />
            </div>
          ))}
        </div>
        <Skeleton className="h-11 w-full rounded-full" />
      </div>
      <div className="bg-card min-w-0 space-y-4 overflow-hidden rounded-2xl border p-4 sm:p-6">
        <Skeleton className="h-5 w-16" />
        <Skeleton className="h-12 w-full rounded-full" />
        <Skeleton className="h-12 w-full rounded-full" />
        <div className="-mx-4 -mb-4 sm:-mx-6 sm:-mb-6">
          <UserRows count={8} />
        </div>
      </div>
    </div>
  );
}

export function CookieSkeleton() {
  return (
    <div data-page-loading aria-busy="true" aria-label="Memuat" className="flex w-full flex-col gap-6">
      <div className="space-y-2">
        <Skeleton className="h-7 w-48" />
        <Skeleton className="h-4 w-full max-w-md" />
      </div>
      <div className="bg-card overflow-hidden rounded-2xl border">
        <div className="p-4 sm:px-6">
          <Skeleton className="h-5 w-28" />
        </div>
        <div className="divide-y border-t">
          {Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className="flex justify-between gap-4 px-4 py-3 sm:px-6">
              <Skeleton className="h-4 w-32" />
              <Skeleton className="h-4 w-24" />
            </div>
          ))}
        </div>
      </div>
      <div className="bg-card space-y-4 rounded-2xl border p-4 sm:p-6">
        <Skeleton className="h-5 w-28" />
        <Skeleton className="h-12 w-full rounded-full sm:w-56" />
        <Skeleton className="h-4 w-full" />
      </div>
    </div>
  );
}
