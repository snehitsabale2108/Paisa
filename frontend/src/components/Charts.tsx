import { Table2 } from "lucide-react";
import { useState, type ReactNode } from "react";
import { Bar, BarChart, CartesianGrid, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { day, monthName, money, iso } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { MonthRow } from "@/lib/types";
import { Button } from "./ui/button";
import { Card, CardTitle } from "./ui/misc";

const axis = { tick: { fill: "var(--muted)", fontSize: 13 }, tickLine: false, axisLine: false } as const;
const short = (n: number) => (n === 0 ? "0" : money(n, { compact: true }).replace("T", "K"));

function Tip({ title, rows }: { title: string; rows: { name: string; value: number; color?: string }[] }) {
  return (
    <div className="rounded-xl border bg-surface px-3 py-2 shadow-lg">
      <p className="text-muted">{title}</p>
      {rows.map((r) => <p key={r.name} className="flex items-center gap-2">{r.color && <span className="size-2.5 rounded-full" style={{ background: r.color }} />}{r.name} <span className="num ml-auto pl-3">{money(r.value)}</span></p>)}
    </div>
  );
}

/** Every chart can be switched to a table, for screen readers and for exact numbers. */
export function ChartCard({ title, className, chart, head, rows, legend, tall }: { tall?: boolean; title: string; className?: string; chart: ReactNode; head: string[]; rows: (string | number)[][]; legend?: { name: string; color: string }[] }) {
  const t = useT();
  const [table, setTable] = useState(false);
  return (
    <Card className={className}>
      <CardTitle action={<Button variant="ghost" size="iconSm" aria-pressed={table} aria-label={t(table ? "Show as chart" : "Show as table")} title={t(table ? "Show as chart" : "Show as table")} onClick={() => setTable(!table)}><Table2 size={18} className={table ? "text-brand" : "text-muted"} /></Button>}>{title}</CardTitle>
      {table ? (
        <div className="max-h-64 overflow-y-auto">
          <table className="w-full">
            <thead><tr>{head.map((h, i) => <th key={h} className={`sticky top-0 bg-surface pb-2 font-medium text-muted ${i ? "text-right" : "text-left"}`}>{h}</th>)}</tr></thead>
            <tbody>{rows.map((r) => <tr key={r[0]} className="border-t">{r.map((c, i) => <td key={i} className={`py-1.5 ${i ? "tnum text-right" : ""}`}>{typeof c === "number" ? money(c) : c}</td>)}</tr>)}</tbody>
          </table>
        </div>
      ) : (
        <>
          {legend && <ul className="mb-2 flex gap-5">{legend.map((l) => <li key={l.name} className="flex items-center gap-2 text-muted"><span className="size-3 rounded-sm" style={{ background: l.color }} />{l.name}</li>)}</ul>}
          <div className={tall ? "h-80" : "h-56"} aria-hidden>{chart}</div>
        </>
      )}
    </Card>
  );
}

export function DailySpending({ days, className }: { days: { date: string; spent: number }[]; className?: string }) {
  const t = useT();
  return (
    <ChartCard title={t("Spending day by day")} className={className} head={[t("Date"), t("Spent")]} rows={days.map((d) => [day(d.date), d.spent])}
      chart={
        <ResponsiveContainer>
          <BarChart data={days} margin={{ top: 4, right: 0, left: -8, bottom: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--line)" />
            <XAxis dataKey="date" {...axis} minTickGap={28} tickFormatter={(d: string) => String(Number(d.slice(8)))} />
            <YAxis {...axis} width={56} tickFormatter={short} />
            <Tooltip cursor={{ fill: "var(--sunken)" }} content={({ active, payload }) => active && payload?.[0] ? <Tip title={day(payload[0].payload.date)} rows={[{ name: t("Spent"), value: payload[0].payload.spent }]} /> : null} />
            <Bar dataKey="spent" radius={[4, 4, 0, 0]} maxBarSize={18} isAnimationActive={false}>
              {days.map((d) => <Cell key={d.date} fill={d.date === iso() ? "var(--marigold)" : "var(--chart-a)"} />)}
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      } />
  );
}

export function InAndOut({ rows, className, tall }: { rows: MonthRow[]; className?: string; tall?: boolean }) {
  const t = useT();
  const legend = [{ name: t("Money in"), color: "var(--chart-a)" }, { name: t("Money out"), color: "var(--chart-b)" }];
  return (
    <ChartCard tall={tall} title={t("Money in and out")} className={className} legend={legend} head={[t("Month"), t("Money in"), t("Money out")]} rows={rows.map((r) => [monthName(r.month), r.income, r.expense])}
      chart={
        <ResponsiveContainer>
          <BarChart data={rows} barGap={2} margin={{ top: 4, right: 0, left: -8, bottom: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--line)" />
            <XAxis dataKey="month" {...axis} tickFormatter={(m: string) => monthName(m, true)} />
            <YAxis {...axis} width={56} tickFormatter={short} />
            <Tooltip cursor={{ fill: "var(--sunken)" }} content={({ active, payload }) => active && payload?.[0] ? <Tip title={monthName(payload[0].payload.month)} rows={[{ ...legend[0], value: payload[0].payload.income }, { ...legend[1], value: payload[0].payload.expense }]} /> : null} />
            <Bar dataKey="income" fill="var(--chart-a)" radius={[4, 4, 0, 0]} maxBarSize={24} isAnimationActive={false} />
            <Bar dataKey="expense" fill="var(--chart-b)" radius={[4, 4, 0, 0]} maxBarSize={24} isAnimationActive={false} />
          </BarChart>
        </ResponsiveContainer>
      } />
  );
}
