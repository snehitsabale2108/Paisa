import {
  Bell, ChartPie, CircleGauge, CreditCard, FileText, HandCoins, House, LogOut, Menu, MessageCircle, Plus, ReceiptText, Repeat, Settings, ShieldCheck, Target, TrendingUp, Upload, Users,
  type LucideIcon,
} from "lucide-react";
import { DropdownMenu as M } from "radix-ui";
import { useEffect, useState, type ReactNode } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { cn } from "@/lib/cn";
import { useAction, useGet } from "@/lib/data";
import { day } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { Notice } from "@/lib/types";
import { Logo } from "./Coin";
import { openTransaction, TransactionHost } from "./TransactionDialog";
import { Button } from "./ui/button";
import { Dialog } from "./ui/dialog";

type Item = [to: string, label: string, icon: LucideIcon];
const GROUPS: { title: string; items: Item[] }[] = [
  { title: "Every day", items: [["/", "Home", House], ["/transactions", "Transactions", ReceiptText], ["/budgets", "Budgets", ChartPie], ["/goals", "Goals", Target], ["/investments", "Investments", TrendingUp], ["/bills", "Bills", Repeat]] },
  { title: "Understand", items: [["/insights", "Insights", CircleGauge], ["/assistant", "Ask Paisa", MessageCircle], ["/reports", "Reports", FileText]] },
  { title: "Manage", items: [["/accounts", "Accounts", CreditCard], ["/import", "Import", Upload], ["/splits", "Split with friends", Users], ["/loans", "Loans", HandCoins], ["/settings", "Settings", Settings]] },
];

function Nav({ onPick }: { onPick?: () => void }) {
  const t = useT();
  const { user } = useAuth();
  return (
    <nav aria-label={t("Main")} className="space-y-5">
      {GROUPS.map((g) => (
        <div key={g.title}>
          <p className="mb-1 px-3 text-[0.95rem] text-muted">{t(g.title)}</p>
          {[...g.items, ...(g.title === "Manage" && user?.role === "ADMIN" ? [["/admin", "Admin", ShieldCheck] as Item] : [])].map(([to, label, Icon]) => (
            <NavLink key={to} to={to} end={to === "/"} onClick={onPick}
              className={({ isActive }) => cn("flex min-h-10 items-center gap-3 rounded-xl px-3 font-medium", isActive ? "bg-brand text-brand-ink" : "hover:bg-sunken")}>
              <Icon size={19} aria-hidden /> {t(label)}
            </NavLink>
          ))}
        </div>
      ))}
    </nav>
  );
}

function Notices() {
  const t = useT();
  const navigate = useNavigate();
  const q = useGet<Notice[]>("/api/notifications");
  const read = useAction(() => api.post("/api/notifications/read"), { quiet: true });
  const unread = q.data?.filter((n) => !n.readAt).length ?? 0;
  return (
    <M.Root onOpenChange={(o) => { if (!o && unread) read.mutate(undefined); }}>
      <M.Trigger className="relative grid size-11 place-items-center rounded-xl hover:bg-sunken" aria-label={unread ? t("Notifications, {n} new", { n: unread }) : t("Notifications")}>
        <Bell size={21} />
        {unread > 0 && <span className="num absolute top-1 right-1 grid h-5 min-w-5 place-items-center rounded-full bg-marigold px-1 text-xs text-marigold-ink">{unread}</span>}
      </M.Trigger>
      <M.Portal>
        <M.Content align="end" sideOffset={6} collisionPadding={12} className="z-50 max-h-[70dvh] w-[min(22rem,calc(100vw-1.5rem))] animate-[pop_.15s_ease-out] overflow-y-auto rounded-2xl border bg-surface p-2 shadow-xl">
          <M.Label className="px-3 py-2 font-display text-lg font-bold">{t("Notifications")}</M.Label>
          {q.data?.length ? q.data.map((n) => (
            <M.Item key={n.id} onSelect={() => n.link && navigate(n.link)} className="flex cursor-pointer gap-3 rounded-xl px-3 py-2 outline-none data-[highlighted]:bg-sunken">
              <span className={cn("mt-2 size-2 shrink-0 rounded-full", n.readAt ? "bg-transparent" : "bg-marigold")} />
              <span><span className="block">{n.message}</span><span className="text-[0.95rem] text-muted">{day(n.createdAt)}</span></span>
            </M.Item>
          )) : <p className="px-3 pb-3 text-muted">{t("Nothing new. Bill and budget alerts will show up here.")}</p>}
        </M.Content>
      </M.Portal>
    </M.Root>
  );
}

export function Shell({ children }: { children: ReactNode }) {
  const t = useT();
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  const [more, setMore] = useState(false);
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  const tab = (to: string, label: string, Icon: LucideIcon) => (
    <NavLink to={to} end={to === "/"} className={({ isActive }) => cn("flex min-h-14 flex-1 flex-col items-center justify-center gap-0.5 text-sm", isActive ? "font-semibold text-brand" : "text-muted")}>
      <Icon size={22} aria-hidden /> {t(label)}
    </NavLink>
  );
  return (
    <div className="min-h-dvh lg:pl-64">
      <a href="#main" className="sr-only z-50 rounded-xl bg-marigold px-4 py-2 text-marigold-ink focus:not-sr-only focus:fixed focus:top-3 focus:left-3">{t("Skip to content")}</a>
      <aside className="fixed inset-y-0 left-0 hidden w-64 flex-col overflow-y-auto border-r bg-surface px-4 py-5 lg:flex">
        <Link to="/" className="mb-6 flex items-center gap-3 px-2"><Logo size={40} /><span className="font-display text-2xl leading-none font-bold">Paisa</span></Link>
        <Nav />
        <button onClick={logout} className="mt-5 flex min-h-10 items-center gap-3 rounded-xl px-3 font-medium text-muted hover:bg-sunken"><LogOut size={19} aria-hidden /> {t("Log out")}</button>
      </aside>

      <header className="sticky top-0 z-30 flex h-16 items-center gap-2 bg-ground/95 px-4 lg:px-8">
        <Link to="/" className="flex items-center gap-2 lg:hidden"><Logo size={34} /><span className="font-display text-xl font-bold">Paisa</span></Link>
        <div className="ml-auto flex items-center gap-2">
          <Notices />
          <Button variant="accent" className="hidden lg:inline-flex" onClick={() => openTransaction()}><Plus size={19} /> {t("Add transaction")}</Button>
          <Link to="/settings" aria-label={t("Settings")} className="num grid size-10 place-items-center rounded-full bg-brand-soft text-brand">{user!.name.charAt(0).toUpperCase()}</Link>
        </div>
      </header>

      <main id="main" className="mx-auto max-w-6xl px-4 pt-2 pb-28 lg:px-8 lg:pb-12">{children}</main>

      <nav aria-label={t("Main")} className="fixed inset-x-0 bottom-0 z-30 flex border-t bg-surface pb-[env(safe-area-inset-bottom)] lg:hidden">
        {tab("/", "Home", House)}
        {tab("/transactions", "Money", ReceiptText)}
        <div className="grid flex-1 place-items-center">
          <button onClick={() => openTransaction()} aria-label={t("Add transaction")} className="-mt-7 grid size-14 place-items-center rounded-full border-4 border-ground bg-marigold text-marigold-ink"><Plus size={26} strokeWidth={2.6} /></button>
        </div>
        {tab("/assistant", "Ask Paisa", MessageCircle)}
        <button onClick={() => setMore(true)} className="flex min-h-14 flex-1 flex-col items-center justify-center gap-0.5 text-sm text-muted"><Menu size={22} aria-hidden /> {t("More")}</button>
      </nav>
      <Dialog open={more} onOpenChange={setMore} title={t("More")}>
        <Nav onPick={() => setMore(false)} />
        <Button variant="outline" className="mt-5 w-full" onClick={logout}><LogOut size={18} /> {t("Log out")}</Button>
      </Dialog>
      <TransactionHost />
    </div>
  );
}
