import { Copy, ScanSearch, TriangleAlert } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router";
import { MonthPicker } from "@/components/MonthPicker";
import { TransactionRow } from "@/components/TransactionRow";
import { Button } from "@/components/ui/button";
import { Bar, Card, CardTitle, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAction, useGet } from "@/lib/data";
import { money, monthName, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { Anomaly, Forecast, Health, MonthlyInsights } from "@/lib/types";
import { Tone } from "./Dashboard";

export default function Insights() {
  const t = useT();
  const [month, setMonth] = useState(thisMonth());
  const health = useGet<Health>("/api/insights/health-score");
  const forecast = useGet<Forecast>("/api/insights/forecast");
  const odd = useGet<Anomaly[]>("/api/insights/anomalies");
  const monthly = useGet<MonthlyInsights>(`/api/insights/monthly?month=${month}`);
  const answer = useAction((v: { id: number; status: "OK" | "PROBLEM" }) => api.post(`/api/insights/anomalies/${v.id}`, { status: v.status }), { done: (_, v) => t(v.status === "OK" ? "Marked as fine" : "Noted. Contact your bank or the shop about it.") });
  const scan = useAction(() => api.post<{ found: number }>("/api/insights/anomalies/scan"), { done: (r) => t(r.found ? "{n} payments look unusual" : "Nothing unusual found", { n: r.found }) });
  return (
    <>
      <PageHead title={t("Insights")} text={t("Information about your own records, not financial advice.")} />
      <div className="grid gap-4 lg:grid-cols-12">
        <Card className="lg:col-span-5">
          <CardTitle>{t("Financial health")}</CardTitle>
          <Load q={health}>{(h) => h.score === null ? <Empty title={t("Not enough data yet")} text={t("The score appears after one full month of income and spending.")} /> : (
            <>
              <p><span className="num text-6xl">{h.score}</span> <span className="text-muted">{t("out of 100")}</span> <span className="num ml-2 text-xl">{t(h.label)}</span></p>
              <div className="mt-5 space-y-4">
                {h.parts.map((p) => <div key={p.name}><div className="mb-1 flex justify-between"><span className="font-medium">{t(p.name)}</span><span className="tnum text-muted">{p.score}/100</span></div><Bar percent={p.score} label={t(p.name)} tone={p.score >= 70 ? "good" : p.score >= 40 ? "warn" : "bad"} /><p className="mt-1 text-[0.95rem] text-muted">{p.explanation} {p.advice}</p></div>)}
              </div>
              <p className="mt-4 border-t pt-3 text-[0.95rem] text-muted">{t("Parts count differently: {list}.", { list: h.parts.map((p) => `${t(p.name)} ${p.weight}`).join(", ") })}</p>
            </>
          )}</Load>
        </Card>

        <Card className="lg:col-span-7">
          <CardTitle>{forecast.data ? t("Forecast for {month}", { month: monthName(forecast.data.month) }) : t("Forecast")}</CardTitle>
          <Load q={forecast} height="h-80">{(f) => !f.rows.length ? <Empty title={t("Too early to say")} text={t("The forecast needs at least one full month of spending.")} /> : (
            <>
              <p className="mb-1"><span className="num text-4xl">{money(f.total)}</span> <span className="text-muted">{t("expected spending")}</span></p>
              <p className="mb-5 text-[0.95rem] text-muted">{t(f.modelUsed ? "Made by a trained model from {n} months of your spending." : "The average of your last months. The model steps in after four months of data.", { n: f.monthsOfData })}</p>
              <ForecastRows f={f} />
            </>
          )}</Load>
        </Card>

        <Card className="lg:col-span-12">
          <CardTitle action={<Button variant="outline" size="sm" busy={scan.isPending} onClick={() => scan.mutate(undefined)}><ScanSearch size={17} /> {t("Check again")}</Button>}>{t("Please check these payments")}</CardTitle>
          <Load q={odd}>{(list) => !list.length ? <p className="text-muted">{t("Nothing looks unusual right now.")}</p> : (
            <ul className="grid gap-4 md:grid-cols-2">
              {list.map((a) => (
                <li key={a.id} className="rounded-2xl bg-sunken p-4">
                  <p className="flex gap-2 font-medium">{a.kind === "DUPLICATE" ? <Copy size={18} className="mt-1 shrink-0 text-warn" /> : <TriangleAlert size={18} className="mt-1 shrink-0 text-warn" />}{a.reason}</p>
                  <div className="my-2 rounded-xl bg-surface p-1"><TransactionRow x={a.transaction} showDate /></div>
                  <div className="flex gap-2"><Button size="sm" onClick={() => answer.mutate({ id: a.id, status: "OK" })}>{t("This is fine")}</Button><Button size="sm" variant="outline" onClick={() => answer.mutate({ id: a.id, status: "PROBLEM" })}>{t("Something is wrong")}</Button></div>
                </li>
              ))}
            </ul>
          )}</Load>
        </Card>

        <Card className="lg:col-span-12">
          <CardTitle action={<MonthPicker month={month} onChange={setMonth} />}>{t("The month in short")}</CardTitle>
          <Load q={monthly}>{(m) => !m.insights.length ? <p className="text-muted">{t("Nothing recorded in this month.")}</p> : (
            <>
              {m.summary && <p className="mb-5 max-w-prose text-lg">{m.summary}</p>}
              <ul className="grid gap-x-8 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">{m.insights.map((i) => <li key={i.title}><Link to={i.link} className="flex gap-3"><Tone tone={i.tone} /><span><span className="block font-semibold">{i.title}</span><span className="text-muted">{i.text}</span></span></Link></li>)}</ul>
            </>
          )}</Load>
        </Card>
      </div>
    </>
  );
}

/** The bar is the forecast, the pale band is the likely range. */
function ForecastRows({ f }: { f: Forecast }) {
  const t = useT();
  const rows = f.rows.slice(0, 12);
  const max = Math.max(...rows.map((r) => Math.max(r.high, r.amount)));
  const pc = (n: number) => `${(n / max) * 100}%`;
  return (
    <ul className="space-y-3">
      {rows.map((r) => (
        <li key={r.categoryId}>
          <div className="mb-1 flex justify-between gap-2"><span>{t(r.category)}</span><span><span className="num tnum">{money(r.amount)}</span> {r.high - r.low > r.amount * 0.05 && <span className="tnum text-[0.95rem] text-muted">({money(r.low)} – {money(r.high)})</span>}</span></div>
          <div className="relative h-2.5 rounded-full bg-sunken"><span className="absolute inset-y-0 rounded-full bg-(--chart-a) opacity-30" style={{ left: pc(r.low), width: pc(r.high - r.low) }} /><span className="absolute inset-y-0 left-0 rounded-full bg-(--chart-a)" style={{ width: pc(r.amount) }} /></div>
        </li>
      ))}
    </ul>
  );
}
