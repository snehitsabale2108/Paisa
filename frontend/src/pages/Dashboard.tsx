import { ArrowDownRight, ArrowUpRight, Info, Upload } from "lucide-react";
import { Link } from "react-router";
import { Coin, Rosette } from "@/components/Coin";
import { DailySpending, InAndOut } from "@/components/Charts";
import { QuickAdd } from "@/components/QuickAdd";
import { TransactionRow } from "@/components/TransactionRow";
import { openTransaction } from "@/components/TransactionDialog";
import { Button } from "@/components/ui/button";
import { Bar, Card, CardTitle, Load, Skeleton } from "@/components/ui/misc";
import { useAuth } from "@/lib/auth";
import { useCategories, useGet } from "@/lib/data";
import { day, daysUntil, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { BillList, Budget, MonthlyInsights, MonthRow, SafeToSpend, Summary, TransactionPage } from "@/lib/types";

const more = (to: string, label: string) => <Link to={to} className="font-medium text-brand">{label}</Link>;

export default function Dashboard() {
  const t = useT();
  const { user } = useAuth();
  const safe = useGet<SafeToSpend>("/api/insights/safe-to-spend");
  const summary = useGet<Summary>("/api/analytics/summary");
  const trends = useGet<MonthRow[]>("/api/analytics/trends?months=6");
  const recent = useGet<TransactionPage>("/api/transactions?size=30");
  const budgets = useGet<Budget[]>("/api/budgets");
  const bills = useGet<BillList>("/api/bills");
  const insights = useGet<MonthlyInsights>("/api/insights/monthly");
  const hour = new Date().getHours();
  const hello = hour < 12 ? "Good morning, {name}" : hour < 17 ? "Good afternoon, {name}" : "Good evening, {name}";
  const empty = recent.data?.total === 0;
  const next = bills.data?.items.filter((b) => b.active).slice(0, 4) ?? [];

  return (
    <>
      <h1 className="mb-4 text-2xl sm:text-3xl">{t(hello, { name: user!.name.split(" ")[0] })}</h1>
      <div className="grid gap-4 lg:grid-cols-12">
        <div className="lg:col-span-8">{safe.data ? <Hero s={safe.data} empty={!!empty} /> : <Skeleton className="h-72 rounded-3xl" />}</div>
        <Card className="lg:col-span-4"><QuickAdd recent={recent.data?.items ?? []} /></Card>

        {empty ? <FirstSteps /> : (
          <>
            {summary.data ? <DailySpending days={summary.data.days} className="lg:col-span-8" /> : <Skeleton className="h-72 lg:col-span-8" />}
            <Card className="lg:col-span-4">
              <CardTitle>{t("This month")}</CardTitle>
              <Load q={summary}>{(s) => <MonthTotals s={s} />}</Load>
            </Card>

            <Card className="lg:col-span-5">
              <CardTitle action={more("/reports", t("Reports"))}>{t("Where it went")}</CardTitle>
              <Load q={summary}>{(s) => <CategoryBars s={s} />}</Load>
            </Card>
            {trends.data ? <InAndOut tall rows={trends.data} className="lg:col-span-7" /> : <Skeleton className="h-80 lg:col-span-7" />}

            <Card className="lg:col-span-7">
              <CardTitle action={more("/transactions", t("See all"))}>{t("Latest")}</CardTitle>
              <Load q={recent}>{(r) => <div className="-mx-2">{r.items.slice(0, 8).map((x) => <TransactionRow key={x.id} x={x} showDate />)}</div>}</Load>
            </Card>
            <div className="space-y-4 lg:col-span-5">
              <Card>
                <CardTitle action={more("/budgets", t("See all"))}>{t("Budgets")}</CardTitle>
                <Load q={budgets}>{(b) => b.length ? (
                  <ul className="space-y-3">{b.slice(0, 4).map((x) => (
                    <li key={x.id}><div className="mb-1 flex justify-between gap-2"><span>{t(x.category)}</span><span className="tnum text-muted">{money(x.spent)} / {money(x.limit)}</span></div>
                      <Bar percent={x.percent} tone={x.percent > 100 ? "bad" : x.percent >= 80 ? "warn" : "brand"} label={t(x.category)} /></li>
                  ))}</ul>
                ) : <p className="text-muted">{t("Set a limit for a category and see here how much is left.")}</p>}</Load>
              </Card>
              <Card>
                <CardTitle action={more("/bills", t("See all"))}>{t("Coming up")}</CardTitle>
                <Load q={bills}>{() => next.length ? <ul className="space-y-1">{next.map((b) => <BillLine key={b.id} categoryId={b.categoryId} name={b.merchant} due={b.nextDue} amount={b.amount} />)}</ul> : <p className="text-muted">{t("No bills on the list yet.")}</p>}</Load>
              </Card>
            </div>

            {!!insights.data?.insights.length && (
              <Card className="lg:col-span-12">
                <CardTitle action={more("/insights", t("All insights"))}>{t("What stands out")}</CardTitle>
                <ul className="grid gap-x-8 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">
                  {insights.data.insights.slice(0, 6).map((i) => (
                    <li key={i.title}><Link to={i.link} className="flex gap-3"><Tone tone={i.tone} /><span><span className="block font-semibold">{i.title}</span><span className="text-muted">{i.text}</span></span></Link></li>
                  ))}
                </ul>
              </Card>
            )}
          </>
        )}
      </div>
    </>
  );
}

export function Tone({ tone }: { tone: "good" | "warn" | "info" }) {
  const [Icon, style] = tone === "good" ? [ArrowDownRight, "bg-good-soft text-good"] as const : tone === "warn" ? [ArrowUpRight, "bg-warn-soft text-warn"] as const : [Info, "bg-brand-soft text-brand"] as const;
  return <span className={`grid size-9 shrink-0 place-items-center rounded-full ${style}`} aria-hidden><Icon size={18} /></span>;
}

/** The one number the app is about, with the whole sum visible underneath. */
function Hero({ s, empty }: { s: SafeToSpend; empty: boolean }) {
  const t = useT();
  const parts: [string, string, number][] = [["", "Money in", s.income], ["−", "Already spent", s.spent], ["−", "Bills to come", s.bills], ["−", "Goals and investing", s.goals]];
  return (
    <section className="relative flex h-full flex-col justify-between overflow-hidden rounded-3xl bg-panel p-6 text-white sm:p-8">
      <Rosette className="-top-40 -right-44 w-[30rem] text-white/14" />
      <div className="relative">
        <h2 className="font-sans text-lg font-medium text-white/85">{t("Safe to spend today")}</h2>
        <p className="num mt-1 text-6xl leading-none text-marigold sm:text-7xl">{money(s.today)}</p>
        <p className="mt-3 max-w-md text-white/85">
          {empty || s.income === 0 ? t("Add your income and payments, and this number becomes yours.")
            : s.leftover <= 0 ? t("This month's money is used up. Spending more would eat into bills or goals.")
              : s.today === 0 ? t("You have used today's share. Tomorrow you get {amount} again.", { amount: money(s.perDay) })
                : s.limitedByBalance ? t("Based on what is in your accounts, which is less than your plan for the month.")
                  : t("Your bills and goals are already covered.")}
        </p>
      </div>
      <dl className="relative mt-7 grid grid-cols-2 gap-x-4 gap-y-3 border-t border-white/20 pt-4 sm:grid-cols-4">
        {parts.map(([sign, label, n]) => (
          <div key={label}><dt className="text-[0.95rem] text-white/75">{t(label)}</dt><dd className="num text-xl">{sign && <span className="mr-1 text-white/60">{sign}</span>}{money(n)}</dd></div>
        ))}
      </dl>
      {!s.limitedByBalance && s.leftover > 0 && <p className="relative mt-3 text-white/85">{t("That leaves {left}, shared over the next {n} days.", { left: money(s.leftover), n: s.daysLeft })}</p>}
    </section>
  );
}

function MonthTotals({ s }: { s: Summary }) {
  const t = useT();
  const diff = s.expense - s.previousExpense;
  return (
    <dl className="space-y-4">
      <div><dt className="text-muted">{t("Money in")}</dt><dd className="num text-2xl">{money(s.income)}</dd></div>
      <div><dt className="text-muted">{t("Money out")}</dt><dd className="num text-2xl">{money(s.expense)}</dd>
        {s.previousExpense > 0 && Math.abs(diff) >= 1 && <dd className={diff > 0 ? "text-warn" : "text-good"}>{t(diff > 0 ? "{amount} more than by this day last month" : "{amount} less than by this day last month", { amount: money(Math.abs(diff)) })}</dd>}</div>
      <div className="border-t pt-3"><dt className="text-muted">{t(s.net >= 0 ? "Kept so far" : "Overspent by")}</dt><dd className="num text-2xl">{money(Math.abs(s.net))}</dd></div>
    </dl>
  );
}

export function CategoryBars({ s, limit = 7 }: { s: Pick<Summary, "categories">; limit?: number }) {
  const t = useT();
  const { byId } = useCategories();
  if (!s.categories.length) return <p className="text-muted">{t("No spending this month yet.")}</p>;
  const top = s.categories.slice(0, limit);
  const rest = s.categories.slice(limit);
  const max = top[0].amount;
  return (
    <ul className="space-y-3">
      {top.map((c) => {
        const cat = c.categoryId ? byId.get(c.categoryId) : undefined;
        return (
          <li key={c.category}>
            <Link to={`/transactions?categoryId=${c.categoryId ?? -1}`} className="flex items-center gap-3">
              <Coin icon={cat?.icon} color={cat?.color} seed={cat?.id} size={36} />
              <span className="min-w-0 flex-1"><span className="mb-1 flex justify-between gap-2"><span className="truncate">{t(c.category)}</span><span className="num tnum">{money(c.amount)}</span></span><Bar tone="chart" percent={(c.amount / max) * 100} /></span>
            </Link>
          </li>
        );
      })}
      {rest.length > 0 && <li className="flex justify-between text-muted"><span>{t("{n} smaller categories", { n: rest.length })}</span><span className="tnum">{money(rest.reduce((a, c) => a + c.amount, 0))}</span></li>}
    </ul>
  );
}

function BillLine({ categoryId, name, due, amount }: { categoryId: number | null; name: string; due: string; amount: number }) {
  const t = useT();
  const { byId } = useCategories();
  const c = categoryId ? byId.get(categoryId) : undefined;
  const n = daysUntil(due);
  return (
    <li className="flex items-center gap-3 py-1">
      <Coin icon={c?.icon ?? "repeat"} color={c?.color} seed={c?.id} size={38} />
      <span className="min-w-0 flex-1 truncate">{name}<br /><span className={n < 0 ? "text-bad" : "text-muted"}>{n < 0 ? t("Late, was due {date}", { date: day(due) }) : n === 0 ? t("Due today") : n === 1 ? t("Due tomorrow") : t("In {n} days", { n })}</span></span>
      <span className="num tnum">{money(amount)}</span>
    </li>
  );
}

function FirstSteps() {
  const t = useT();
  const steps = [
    { icon: "landmark", color: "indigo", title: "Add your accounts", text: "Bank, UPI, cash and cards, with today's balance.", action: <Button asChild variant="outline"><Link to="/accounts">{t("Add accounts")}</Link></Button> },
    { icon: "shopping-bag", color: "marigold", title: "Bring in your payments", text: "Import a bank statement, or add one payment by hand.", action: <><Button asChild><Link to="/import"><Upload size={18} /> {t("Import a statement")}</Link></Button><Button variant="outline" onClick={() => openTransaction()}>{t("Add transaction")}</Button></> },
    { icon: "target", color: "rani", title: "Set a budget or a goal", text: "Then Paisa can tell you what is safe to spend.", action: <Button asChild variant="outline"><Link to="/budgets">{t("Set a budget")}</Link></Button> },
  ];
  return (
    <Card className="lg:col-span-12">
      <h2 className="text-xl">{t("Three things to do first")}</h2>
      <ol className="mt-4 grid gap-6 md:grid-cols-3">
        {steps.map((s, i) => <li key={s.title}><Coin icon={s.icon} color={s.color} seed={i} size={52} /><h3 className="mt-2 text-lg">{t(s.title)}</h3><p className="mb-3 text-muted">{t(s.text)}</p><div className="flex flex-wrap gap-2">{s.action}</div></li>)}
      </ol>
    </Card>
  );
}
