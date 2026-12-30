import { Plus, Trash2, X } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input, Select } from "@/components/ui/field";
import { Card, Empty, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { errorText, useAction, useGet } from "@/lib/data";
import { day, iso, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { money as amountSchema } from "@/lib/schemas";
import type { SplitOverview } from "@/lib/types";

export default function Splits() {
  const t = useT();
  const q = useGet<SplitOverview>("/api/splits");
  const [open, setOpen] = useState(false);
  const settle = useAction((person: string) => api.post("/api/splits/settle", { person }), { done: (_, p) => t("Settled with {name}", { name: p }) });
  const remove = useAction((id: number) => api.del(`/api/splits/${id}`), { done: "Split deleted" });
  return (
    <>
      <PageHead title={t("Split with friends")} text={t("Keep track of who owes whom. Everyone pays an equal share.")}><Button onClick={() => setOpen(true)}><Plus size={18} /> {t("Split an expense")}</Button></PageHead>
      <Load q={q}>{(d) => !d.splits.length ? <Card><Empty title={t("Nothing shared yet")} text={t("Split a dinner or a trip and Paisa remembers who still has to pay.")}><Button onClick={() => setOpen(true)}>{t("Split an expense")}</Button></Empty></Card> : (
        <>
          <div className="mb-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {d.friends.map((f) => (
              <Card key={f.person} className="flex items-center gap-3">
                <span className="num grid size-12 shrink-0 place-items-center rounded-full bg-brand-soft text-xl text-brand">{f.person.charAt(0).toUpperCase()}</span>
                <div className="min-w-0 flex-1"><h2 className="truncate text-lg">{f.person}</h2><p className={f.net > 0 ? "text-good" : f.net < 0 ? "text-warn" : "text-muted"}>{f.net > 0 ? t("owes you {amount}", { amount: money(f.net) }) : f.net < 0 ? t("you owe {amount}", { amount: money(-f.net) }) : t("all settled")}</p></div>
                {f.net !== 0 && <Button variant="outline" size="sm" busy={settle.isPending && settle.variables === f.person} onClick={() => settle.mutate(f.person)}>{t("Settle")}</Button>}
              </Card>
            ))}
          </div>
          <h2 className="mb-2 text-xl">{t("Shared expenses")}</h2>
          <Card className="py-2"><ul>{d.splits.map((s) => (
            <li key={s.id} className="flex items-center gap-3 border-b py-3 last:border-0"><div className="min-w-0 flex-1"><p className="font-semibold">{s.title}</p><p className="text-muted">{day(s.date)}, {s.paidBy ? t("{name} paid", { name: s.paidBy }) : t("you paid, shared with {names}", { names: s.shares.map((x) => x.person).join(", ") })}</p></div><span className="num tnum text-lg">{money(s.amount)}</span><Button variant="ghost" size="iconSm" aria-label={t("Delete {name}", { name: s.title })} onClick={() => remove.mutate(s.id)}><Trash2 size={17} /></Button></li>
          ))}</ul></Card>
        </>
      )}</Load>
      <Dialog open={open} onOpenChange={setOpen} title={t("Split an expense")}>{open && <SplitForm known={q.data?.friends.map((f) => f.person) ?? []} done={() => setOpen(false)} />}</Dialog>
    </>
  );
}

function SplitForm({ known, done }: { known: string[]; done: () => void }) {
  const t = useT();
  const [title, setTitle] = useState("");
  const [amount, setAmount] = useState("");
  const [date, setDate] = useState(iso());
  const [friends, setFriends] = useState<string[]>([]);
  const [friend, setFriend] = useState("");
  const [paidBy, setPaidBy] = useState("");
  const [error, setError] = useState<string | null>(null);
  const save = useAction((v: object) => api.post("/api/splits", v), { done: "Split saved", after: done, quiet: true });
  const add = (n: string) => { const x = n.trim().slice(0, 40); if (x && !friends.includes(x)) setFriends([...friends, x]); setFriend(""); };
  const total = amountSchema.safeParse(amount);
  return (
    <form className="space-y-4" onSubmit={(e) => {
      e.preventDefault();
      const all = friend.trim() && !friends.includes(friend.trim()) ? [...friends, friend.trim()] : friends;
      if (!title.trim()) return setError("What was it for?");
      if (!total.success) return setError("Enter an amount above zero.");
      if (!all.length) return setError("Add at least one friend.");
      save.mutate({ title, amount: total.data, date, friends: all, paidBy: paidBy || null }, { onError: (x) => setError(errorText(x)) });
    }}>
      <Field label={t("What was it for?")}>{(p) => <Input {...p} autoFocus maxLength={80} value={title} onChange={(e) => setTitle(e.target.value)} placeholder={t("Dinner at Vaishali")} />}</Field>
      <div className="grid grid-cols-2 gap-3"><Field label={t("Total amount")}>{(p) => <Input {...p} inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="₹" />}</Field><Field label={t("Date")}>{(p) => <Input {...p} type="date" max={iso()} value={date} onChange={(e) => setDate(e.target.value)} />}</Field></div>
      <div>
        <Field label={t("Friends, without you")}>{(p) => <div className="flex gap-2"><Input {...p} value={friend} onChange={(e) => setFriend(e.target.value)} onKeyDown={(e) => { if (e.key === "Enter" && friend.trim()) { e.preventDefault(); add(friend); } }} placeholder={t("Name")} /><Button variant="outline" onClick={() => add(friend)}>{t("Add")}</Button></div>}</Field>
        <div className="mt-2 flex flex-wrap gap-2">
          {friends.map((f) => <span key={f} className="flex items-center gap-1 rounded-full bg-brand-soft py-1 pr-1 pl-3">{f}<button type="button" aria-label={t("Remove {name}", { name: f })} className="grid size-7 place-items-center rounded-full hover:bg-surface" onClick={() => { setFriends(friends.filter((x) => x !== f)); if (paidBy === f) setPaidBy(""); }}><X size={15} /></button></span>)}
          {known.filter((k) => !friends.includes(k)).slice(0, 5).map((k) => <button key={k} type="button" onClick={() => add(k)} className="min-h-9 rounded-full border px-3 hover:bg-sunken">+ {k}</button>)}
        </div>
      </div>
      <Field label={t("Who paid?")}>{(p) => <Select {...p} value={paidBy} onChange={(e) => setPaidBy(e.target.value)}><option value="">{t("I paid")}</option>{friends.map((f) => <option key={f}>{f}</option>)}</Select>}</Field>
      {total.success && friends.length > 0 && <p className="rounded-xl bg-sunken px-3 py-2">{t("About {amount} each, for {n} people.", { amount: money(Math.round((total.data / (friends.length + 1)) * 100) / 100), n: friends.length + 1 })}</p>}
      {error && <p role="alert" className="rounded-xl bg-bad-soft px-3 py-2 text-bad">{t(error)}</p>}
      <Button type="submit" className="w-full" busy={save.isPending}>{t("Save split")}</Button>
    </form>
  );
}
