import { Switch as S } from "radix-ui";
import type { ReactNode } from "react";
import { cn } from "@/lib/cn";
import { errorText } from "@/lib/data";
import { useT } from "@/lib/i18n";
import { Button } from "./button";
import { Dialog } from "./dialog";
import { SCALLOP } from "../Coin";

export const Card = ({ className, children }: { className?: string; children: ReactNode }) => (
  <section className={cn("min-w-0 rounded-2xl border bg-surface p-5", className)}>{children}</section>
);

export const CardTitle = ({ children, action }: { children: ReactNode; action?: ReactNode }) => (
  <div className="mb-4 flex min-h-9 items-center justify-between gap-3"><h2 className="text-lg">{children}</h2>{action}</div>
);

export function PageHead({ title, text, children }: { title: string; text?: string; children?: ReactNode }) {
  return (
    <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div><h1 className="text-3xl">{title}</h1>{text && <p className="mt-1 max-w-prose text-muted">{text}</p>}</div>
      {children && <div className="flex flex-wrap gap-2">{children}</div>}
    </header>
  );
}

export const Switch = ({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) => (
  <S.Root checked={checked} onCheckedChange={onChange} aria-label={label} className="relative h-7 w-12 shrink-0 rounded-full bg-line transition-colors data-[state=checked]:bg-brand">
    <S.Thumb className="block size-5 translate-x-1 rounded-full bg-surface transition-transform data-[state=checked]:translate-x-6" />
  </S.Root>
);

export const Skeleton = ({ className }: { className?: string }) => <div className={cn("animate-pulse rounded-2xl bg-sunken", className)} />;

export function Spinner({ size = 40 }: { size?: number }) {
  const t = useT();
  return (
    <svg viewBox="0 0 48 48" width={size} height={size} role="img" aria-label={t("Loading")} className="animate-[turn_2.4s_linear_infinite]">
      <path d={SCALLOP} fill="none" stroke="var(--marigold)" strokeWidth="4" strokeDasharray="90 60" strokeLinecap="round" transform="translate(4 4) scale(.83)" />
    </svg>
  );
}

export function Empty({ title, text, children }: { title: string; text: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center px-4 py-10 text-center">
      <svg viewBox="0 0 48 48" width="56" height="56" aria-hidden><path d={SCALLOP} fill="var(--sunken)" /><circle cx="24" cy="24" r="14" fill="none" stroke="var(--muted)" strokeOpacity=".4" strokeDasharray="3 4" strokeWidth="2" /></svg>
      <h3 className="mt-3 text-lg">{title}</h3>
      <p className="mt-1 max-w-sm text-muted">{text}</p>
      {children && <div className="mt-4 flex flex-wrap justify-center gap-2">{children}</div>}
    </div>
  );
}

/** Shows a loading shape, an error with a retry button, or the content. */
export function Load<T>({ q, height = "h-40", children }: { q: { data?: T; error: unknown; refetch: () => unknown }; height?: string; children: (d: T) => ReactNode }) {
  const t = useT();
  if (q.data !== undefined) return <>{children(q.data)}</>;
  if (q.error) {
    return (
      <div role="alert" className="rounded-2xl bg-bad-soft p-4 text-bad">
        <p>{t(errorText(q.error))}</p>
        <Button variant="outline" size="sm" className="mt-3" onClick={() => q.refetch()}>{t("Try again")}</Button>
      </div>
    );
  }
  return <Skeleton className={height} />;
}

export function Bar({ percent, tone = "brand", label }: { percent: number; tone?: "brand" | "good" | "warn" | "bad" | "chart"; label?: string }) {
  const color = { brand: "var(--brand)", good: "var(--good)", warn: "var(--marigold)", bad: "var(--bad)", chart: "var(--chart-a)" }[tone];
  return (
    <div role={label ? "progressbar" : undefined} aria-label={label} aria-valuenow={label ? Math.round(percent) : undefined} aria-valuemin={label ? 0 : undefined} aria-valuemax={label ? 100 : undefined} className="h-2.5 overflow-hidden rounded-full bg-sunken">
      <div className="h-full origin-left rounded-full transition-[width] duration-500" style={{ width: `${Math.max(percent > 0 ? 2 : 0, Math.min(100, percent))}%`, background: color }} />
    </div>
  );
}

export function Confirm({ open, onClose, onYes, title, text, yes, busy }: { open: boolean; onClose: () => void; onYes: () => void; title: string; text: string; yes: string; busy?: boolean }) {
  const t = useT();
  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()} title={title} description={text}>
      <div className="flex justify-end gap-2">
        <Button variant="outline" onClick={onClose}>{t("Keep it")}</Button>
        <Button variant="danger" busy={busy} onClick={onYes}>{yes}</Button>
      </div>
    </Dialog>
  );
}
