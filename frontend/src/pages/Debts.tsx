import { Pencil, Plus } from "lucide-react";
import { useDeferredValue, useState } from "react";
import { z } from "zod";
import { FormDialog } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAction, useGet } from "@/lib/data";
import { iso, money, monthName, shiftMonth, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { money as amount, name } from "@/lib/schemas";
import type { Debt, Plan, Plans } from "@/lib/types";

const rate = z.union([z.string(), z.number()]).transform((v) => (v === "" ? NaN : Number(v))).refine((n) => n >= 0 && n <= 100, "This rate is not right.");

export default function Debts() {
  const t = useT();
  const q = useGet<Debt[]>("/api/debts");
  const [edit, setEdit] = useState<Partial<Debt> | null>(null);
  const [extra, setExtra] = useState(1000);
  const later = useDeferredValue(extra);
  const plan = useGet<Plans>(`/api/debts/plan?extra=${later}`, !!q.data?.length);
  const save = useAction((v: object) => (edit?.id ? api.put(`/api/debts/${edit.id}`, v) : api.post("/api/debts", v)), { done: "Loan saved", quiet: true });
  const remove = useAction((id: number) => api.del(`/api/debts/${id}`), { done: "Loan removed", after: () => setEdit(null) });
  return (
    <>
      <PageHead title={t("Loans")} text={t("See when you will be free of them, and what a little extra changes.")}><Button onClick={() => setEdit({})}><Plus size={18} /> {t("Add loan")}</Button></PageHead>
      <Load q={q}>{(debts) => !debts.length ? <Card><Empty title={t("No loans added")} text={t("Add a loan or card balance to plan how to pay it off.")}><Button onClick={() => setEdit({})}>{t("Add loan")}</Button></Empty></Card> : (
        <>
          <Card className="py-2"><ul>{debts.map((d) => (
            <li key={d.id} className="flex items-center gap-3 border-b py-3 last:border-0"><div className="min-w-0 flex-1"><p className="font-semibold">{d.name}</p><p className="text-muted">{t("{rate}% interest, {amount} a month", { rate: d.annualRate, amount: money(d.monthlyPayment) })}</p></div><span className="num tnum text-xl">{money(d.balance)}</span><Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: d.name })} onClick={() => setEdit(d)}><Pencil size={17} /></Button></li>
          ))}</ul></Card>
          <section className="mt-8">
            <h2 className="text-2xl">{t("Pay a little extra")}</h2>
            <label className="mt-3 block max-w-md"><span className="flex justify-between"><span className="font-medium">{t("Extra each month")}</span><span className="num text-xl">{money(extra)}</span></span><input type="range" min={0} max={20000} step={500} value={extra} onChange={(e) => setExtra(Number(e.target.value))} className="mt-2 h-8 w-full accent-(--brand)" /></label>
            {plan.data && (plan.data.now.months < 0 && plan.data.avalanche.months < 0
              ? <p className="mt-4 rounded-xl bg-bad-soft px-4 py-3 text-bad">{t("The payments do not cover the interest, so these loans never end. Raise a monthly payment.")}</p>
              : <div className="mt-5 grid gap-4 md:grid-cols-2"><Option title="Highest interest first" text="Costs you the least." p={plan.data.avalanche} now={plan.data.now} /><Option title="Smallest loan first" text="Gives you a finished loan sooner." p={plan.data.snowball} now={plan.data.now} /></div>)}
          </section>
        </>
      )}</Load>
      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit loan" : "Add loan")} save="Save loan" onSave={(v) => save.mutateAsync(v)} schema={z.object({ name: name("Give the loan a name."), balance: amount, annualRate: rate, monthlyPayment: amount })}
        values={{ name: edit.name ?? "", balance: edit.balance ?? "", annualRate: edit.annualRate ?? "", monthlyPayment: edit.monthlyPayment ?? "" }} onDelete={edit.id ? () => remove.mutate(edit.id!) : undefined} deleteLabel={t("Remove")}
        fields={[{ name: "name", label: "Name", placeholder: "Education loan" }, { name: "balance", label: "Left to pay", type: "money" }, { name: "annualRate", label: "Interest per year (%)", type: "number", half: true, placeholder: "9.5" }, { name: "monthlyPayment", label: "EMI", type: "money", half: true }]} />}
    </>
  );
}

function Option({ title, text, p, now }: { title: string; text: string; p: Plan; now: Plan }) {
  const t = useT();
  const at = (m: number) => monthName(shiftMonth(iso().slice(0, 7) || thisMonth(), m));
  const less = now.months < 0 ? 0 : now.interest - p.interest;
  return (
    <Card>
      <h3 className="text-lg">{t(title)}</h3><p className="text-muted">{t(text)}</p>
      <p className="mt-4 text-muted">{t("Free of loans in")}</p><p className="num text-3xl">{p.months < 0 ? t("Never") : at(p.months)}</p>
      <p className="mt-1">{t("{amount} interest in total", { amount: money(Math.round(p.interest)) })}{less >= 1 && <span className="font-medium text-good">, {t("{amount} less than now", { amount: money(Math.round(less)) })}</span>}</p>
      <ol className="mt-4 space-y-1 border-t pt-3">{p.order.map((o, i) => <li key={i} className="flex justify-between gap-3"><span>{o.name}</span><span className="text-muted">{at(o.month)}</span></li>)}</ol>
    </Card>
  );
}
