import { Check, Pencil, Plus, RefreshCw, Undo2 } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { Coin } from "@/components/Coin";
import { FormDialog } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Bar, Card, CardTitle, Confirm, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import { useAccounts, useAction, useGet } from "@/lib/data";
import { day, daysUntil, iso, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { date, money as amount, moneyOrZero, name, optionalId } from "@/lib/schemas";
import type { Transaction } from "@/lib/types";

interface Holding {
  id: number; name: string; type: keyof typeof KINDS; invested: number; value: number; gain: number; gainPercent: number | null;
  valueDate: string; sipAmount: number | null; sipNext: string | null; accountId: number | null;
}
interface Overview {
  invested: number; value: number; gain: number; gainPercent: number | null; accounts: number; cards: number; loans: number; netWorth: number;
  holdings: Holding[]; moves: Transaction[];
}

const KINDS = {
  MUTUAL_FUND: ["Mutual fund", "coins", "teal"], STOCK: ["Stocks", "briefcase", "indigo"], FD: ["Fixed deposit", "landmark", "sky"],
  PF: ["PPF or EPF", "umbrella", "leaf"], NPS: ["NPS", "house", "plum"], GOLD: ["Gold", "gem", "marigold"], OTHER: ["Other", "shapes", "slate"],
} as const;
const SEEDS = Object.keys(KINDS);

const schema = z.object({
  name: name("Give the investment a name.", 80), type: z.string(), invested: moneyOrZero, value: moneyOrZero,
  sipAmount: z.union([z.literal("").transform(() => null), amount]), sipNext: z.union([z.literal("").transform(() => null), date]), accountId: optionalId,
}).refine((v) => (v.sipAmount === null) === (v.sipNext === null), { message: "For a SIP, fill in both the amount and the next date.", path: ["sipAmount"] });

const percent = (p: number | null) => (p === null ? "" : ` (${p > 0 ? "+" : ""}${p}%)`);
const tone = (n: number) => (n > 0 ? "text-good" : n < 0 ? "text-bad" : "text-muted");

export default function Investments() {
  const t = useT();
  const q = useGet<Overview>("/api/investments");
  const accounts = useAccounts().data ?? [];
  const [edit, setEdit] = useState<Partial<Holding> | null>(null);
  const [move, setMove] = useState<Holding | null>(null);
  const [value, setValue] = useState<Holding | null>(null);
  const [gone, setGone] = useState<Holding | null>(null);

  const save = useAction((v: object) => (edit?.id ? api.put(`/api/investments/${edit.id}`, v) : api.post("/api/investments", v)), { done: "Investment saved", quiet: true });
  const put = useAction((v: { way: string; amount: number; accountId: number | null; date: string }) =>
    api.post(`/api/investments/${move!.id}/move`, { amount: v.way === "OUT" ? -v.amount : v.amount, accountId: v.accountId, date: v.date }), { done: "Saved", quiet: true });
  const refresh = useAction((v: { value: number }) => { const { id, name, type, invested, sipAmount, sipNext, accountId } = value!; return api.put(`/api/investments/${id}`, { name, type, invested, sipAmount, sipNext, accountId, ...v }); }, { done: "Value updated", quiet: true });
  const sip = useAction((h: Holding) => api.post(`/api/investments/${h.id}/sip`), { done: (_, h) => t("SIP for {name} recorded", { name: h.name }) });
  const undo = useAction((id: number) => api.del(`/api/investments/moves/${id}`), { done: "Undone" });
  const remove = useAction((h: Holding) => api.del(`/api/investments/${h.id}`), { done: "Investment deleted", after: () => setGone(null) });
  const accountOptions = accounts.filter((a) => a.type !== "CREDIT_CARD").map((a) => ({ value: a.id, label: a.name }));

  return (
    <>
      <PageHead title={t("Investments")} text={t("These are your own numbers. Paisa does not suggest what to buy or sell.")}><Button onClick={() => setEdit({ type: "MUTUAL_FUND" })}><Plus size={18} /> {t("Add investment")}</Button></PageHead>
      <Load q={q} height="h-96">{(d) => !d.holdings.length ? (
        <Card><Empty title={t("No investments yet")} text={t("Add a mutual fund, shares, FD, PPF or gold to see what it is worth and how it is doing.")}><Button onClick={() => setEdit({ type: "MUTUAL_FUND" })}>{t("Add investment")}</Button></Empty></Card>
      ) : (
        <div className="grid items-start gap-4 lg:grid-cols-12">
          <Card className="lg:col-span-7">
            <p className="text-muted">{t("Worth now")}</p>
            <p className="num text-5xl">{money(d.value)}</p>
            <p className={cn("mt-1 text-lg font-medium", tone(d.gain))}>{money(d.gain, { sign: true })}{percent(d.gainPercent)}</p>
            <p className="mt-1 text-muted">{t("You put in {amount}. The percentage is the total so far, not per year.", { amount: money(d.invested) })}</p>
            <h2 className="mt-6 mb-3 text-lg">{t("How it is split")}</h2>
            <Split holdings={d.holdings} total={d.value} />
          </Card>
          <Card className="lg:col-span-5">
            <CardTitle>{t("Net worth")}</CardTitle>
            <p className="num text-4xl">{money(d.netWorth)}</p>
            <dl className="mt-4 space-y-2 border-t pt-4">
              {([["Accounts", d.accounts], ["Investments", d.value], ["Cards", d.cards], ["Loans", -d.loans]] as const).map(([l, n]) => <div key={l} className="flex justify-between"><dt className="text-muted">{t(l)}</dt><dd className="num tnum">{money(n)}</dd></div>)}
            </dl>
          </Card>

          <section className="grid gap-4 md:grid-cols-2 lg:col-span-12">
            {d.holdings.map((h) => {
              const [label, icon, color] = KINDS[h.type];
              const due = h.sipNext ? daysUntil(h.sipNext) : 99;
              return (
                <Card key={h.id}>
                  <div className="flex items-start gap-3">
                    <Coin icon={icon} color={color} seed={SEEDS.indexOf(h.type)} />
                    <div className="min-w-0 flex-1"><h2 className="truncate text-lg">{h.name}</h2><p className="text-muted">{t(label)}</p></div>
                    <Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: h.name })} onClick={() => setEdit(h)}><Pencil size={17} /></Button>
                  </div>
                  <div className="mt-4 flex flex-wrap items-end justify-between gap-x-4 gap-y-1"><p className="num text-3xl">{money(h.value)}</p><p className={cn("font-medium", tone(h.gain))}>{money(h.gain, { sign: true })}{percent(h.gainPercent)}</p></div>
                  <p className="text-[0.95rem] text-muted">{t("Put in {amount}, value from {date}", { amount: money(h.invested), date: day(h.valueDate) })}</p>
                  {h.sipAmount && h.sipNext && <p className={cn("mt-2", due < 0 ? "text-warn" : "")}>{due < 0 ? t("SIP of {amount} was due {date}", { amount: money(h.sipAmount), date: day(h.sipNext) }) : t("SIP of {amount}, next on {date}", { amount: money(h.sipAmount), date: day(h.sipNext) })}</p>}
                  <div className="mt-4 flex flex-wrap gap-2">
                    {h.sipAmount && due <= 7 && <Button size="sm" variant="accent" busy={sip.isPending && sip.variables?.id === h.id} onClick={() => sip.mutate(h)}><Check size={17} /> {t("SIP paid")}</Button>}
                    <Button size="sm" onClick={() => setMove(h)}>{t("Add or take out")}</Button>
                    <Button size="sm" variant="outline" onClick={() => setValue(h)}><RefreshCw size={16} /> {t("Update value")}</Button>
                  </div>
                </Card>
              );
            })}
          </section>

          {d.moves.length > 0 && (
            <Card className="lg:col-span-12">
              <CardTitle>{t("Latest payments")}</CardTitle>
              <ul>{d.moves.map((m) => (
                <li key={m.id} className="flex items-center gap-3 border-b py-2 last:border-0">
                  <span className="min-w-0 flex-1 truncate">{t(m.amount < 0 ? "Taken out of {name}" : "Invested in {name}", { name: m.merchant ?? "" })}<br /><span className="text-[0.95rem] text-muted">{day(m.txnDate, true)}</span></span>
                  <span className="num tnum text-lg">{money(Math.abs(m.amount))}</span>
                  {m.amount > 0 ? <Button variant="ghost" size="iconSm" title={t("Undo")} aria-label={t("Undo")} disabled={undo.isPending} onClick={() => undo.mutate(m.id)}><Undo2 size={17} /></Button> : <span className="w-9" />}
                </li>
              ))}</ul>
            </Card>
          )}
        </div>
      )}</Load>

      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit investment" : "Add investment")} schema={schema} save="Save investment" onSave={(v) => save.mutateAsync(v)}
        onDelete={edit.id ? () => { setGone(edit as Holding); setEdit(null); } : undefined}
        values={{ name: edit.name ?? "", type: edit.type, invested: edit.invested ?? "", value: edit.value ?? "", sipAmount: edit.sipAmount ?? "", sipNext: edit.sipNext ?? "", accountId: edit.accountId ?? "" }}
        fields={[{ name: "name", label: "Name", placeholder: "Nifty 50 index fund" }, { name: "type", label: "Kind", type: "select", options: Object.entries(KINDS).map(([v, k]) => ({ value: v, label: t(k[0]) })) },
          { name: "invested", label: "Put in so far", type: "money", half: true }, { name: "value", label: "Worth now", type: "money", half: true },
          { name: "sipAmount", label: "Monthly SIP, if any", type: "money", half: true }, { name: "sipNext", label: "Next SIP date", type: "date", half: true },
          { name: "accountId", label: "SIP is paid from", type: "select", options: [{ value: "", label: t("First account") }, ...accountOptions] }]} />}
      {move && <FormDialog open onClose={() => setMove(null)} title={move.name} description={t("Investing is not counted as spending.")} save="Save" onSave={(v) => put.mutateAsync(v)}
        schema={z.object({ way: z.string(), amount, accountId: optionalId, date })} values={{ way: "IN", amount: "", accountId: move.accountId ?? accountOptions[0]?.value ?? "", date: iso() }}
        fields={[{ name: "amount", label: "Amount", type: "money" }, { name: "way", label: "What happened?", type: "select", options: [{ value: "IN", label: t("I put money in") }, { value: "OUT", label: t("I took money out") }] },
          { name: "accountId", label: "Account", type: "select", half: true, options: [...accountOptions, { value: "", label: t("Do not change my accounts") }] }, { name: "date", label: "Date", type: "date", half: true }]} />}
      {value && <FormDialog open onClose={() => setValue(null)} title={value.name} description={t("Look it up in your fund, broker or bank app.")} save="Update value" onSave={(v) => refresh.mutateAsync(v)}
        schema={z.object({ value: moneyOrZero })} values={{ value: value.value }} fields={[{ name: "value", label: "Worth now", type: "money" }]} />}
      {gone && <Confirm open onClose={() => setGone(null)} onYes={() => remove.mutate(gone)} busy={remove.isPending} title={t("Delete {name}?", { name: gone.name })} text={t("It disappears from this page. Payments you already made stay in Transactions.")} yes={t("Delete investment")} />}
    </>
  );
}

function Split({ holdings, total }: { holdings: Holding[]; total: number }) {
  const t = useT();
  const sums = Object.entries(KINDS).map(([k, v]) => ({ label: v[0], amount: holdings.filter((h) => h.type === k).reduce((a, h) => a + h.value, 0) })).filter((s) => s.amount > 0).sort((a, b) => b.amount - a.amount);
  return (
    <ul className="space-y-3">
      {sums.map((s) => <li key={s.label}><div className="mb-1 flex justify-between gap-2"><span>{t(s.label)}</span><span><span className="num tnum">{money(s.amount)}</span> <span className="tnum text-muted">{Math.round((s.amount / total) * 100)}%</span></span></div><Bar tone="chart" percent={(s.amount / total) * 100} /></li>)}
    </ul>
  );
}
