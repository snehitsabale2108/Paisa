import { Banknote, CreditCard, Landmark, Pencil, Plus, Smartphone } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { FormDialog } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Card, Confirm, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAccounts, useAction } from "@/lib/data";
import { money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { anyMoney, name } from "@/lib/schemas";
import type { Account } from "@/lib/types";

const KINDS = { BANK: ["Bank account", Landmark, "indigo"], UPI: ["UPI wallet", Smartphone, "teal"], CASH: ["Cash", Banknote, "leaf"], CREDIT_CARD: ["Credit card", CreditCard, "rani"] } as const;
const schema = z.object({ name: name("Give the account a name."), type: z.string(), openingBalance: anyMoney });

export default function Accounts() {
  const t = useT();
  const q = useAccounts();
  const [edit, setEdit] = useState<Partial<Account> | null>(null);
  const [gone, setGone] = useState<Account | null>(null);
  const save = useAction((v: object) => (edit?.id ? api.put(`/api/accounts/${edit.id}`, v) : api.post("/api/accounts", v)), { done: "Account saved", quiet: true });
  const remove = useAction((a: Account) => api.del(`/api/accounts/${a.id}`), { done: "Account deleted", after: () => setGone(null) });
  return (
    <>
      <PageHead title={t("Accounts")} text={t("Everywhere you keep money. Balances change as you add payments.")}><Button onClick={() => setEdit({ type: "BANK" })}><Plus size={18} /> {t("Add account")}</Button></PageHead>
      <Load q={q}>{(list) => {
        const have = list.filter((a) => a.type !== "CREDIT_CARD").reduce((s, a) => s + a.balance, 0);
        const owe = list.filter((a) => a.type === "CREDIT_CARD").reduce((s, a) => s + a.balance, 0);
        return (
          <>
            <div className="mb-5 flex flex-wrap gap-x-12 gap-y-3"><div><p className="text-muted">{t("You have")}</p><p className="num text-4xl">{money(have)}</p></div>{owe < 0 && <div><p className="text-muted">{t("Owed on cards")}</p><p className="num text-4xl">{money(-owe)}</p></div>}</div>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {list.map((a) => {
                const [label, Icon, color] = KINDS[a.type];
                return (
                  <Card key={a.id} className="flex flex-col justify-between">
                    <div className="flex items-start gap-3"><span className="grid size-11 place-items-center rounded-xl" style={{ background: `var(--c-${color}-bg)`, color: `var(--c-${color})` }}><Icon size={21} /></span><div className="min-w-0 flex-1"><h2 className="truncate text-lg">{a.name}</h2><p className="text-muted">{t(label)}</p></div><Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: a.name })} onClick={() => setEdit(a)}><Pencil size={17} /></Button></div>
                    <div className="mt-6 flex items-end justify-between"><p className="num text-3xl">{money(a.balance)}</p><p className="text-muted">{t("{n} payments", { n: a.transactions })}</p></div>
                  </Card>
                );
              })}
            </div>
          </>
        );
      }}</Load>
      {edit && <FormDialog open onClose={() => setEdit(null)} title={t(edit.id ? "Edit account" : "Add account")} schema={schema} save="Save account" onSave={(v) => save.mutateAsync(v)}
        values={{ name: edit.name ?? "", type: edit.type, openingBalance: edit.openingBalance ?? "" }} onDelete={edit.id ? () => { setGone(edit as Account); setEdit(null); } : undefined}
        fields={[{ name: "name", label: "Name", placeholder: "HDFC Savings" }, { name: "type", label: "Kind", type: "select", options: Object.entries(KINDS).map(([value, k]) => ({ value, label: t(k[0]) })) },
          { name: "openingBalance", label: "Starting balance", type: "money", hint: edit.type === "CREDIT_CARD" ? "For a card, enter what you owe with a minus sign." : "What was in it before the first payment you add here." }]} />}
      {gone && <Confirm open onClose={() => setGone(null)} onYes={() => remove.mutate(gone)} busy={remove.isPending} title={t("Delete {name}?", { name: gone.name })} text={t("Its {n} payments will be deleted too. This cannot be undone.", { n: gone.transactions })} yes={t("Delete account")} />}
    </>
  );
}
