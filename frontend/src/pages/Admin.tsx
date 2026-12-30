import { RefreshCw } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { Coin } from "@/components/Coin";
import { FormDialog, type FieldDef } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Card, CardTitle, Load, PageHead } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { useAction, useGet } from "@/lib/data";
import { day } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { name } from "@/lib/schemas";
import type { AdminOverview, Category } from "@/lib/types";

const ACTIONS: Record<string, string> = { LOGIN: "Logged in", REGISTERED: "Created an account", PASSWORD_CHANGED: "Changed password", PASSWORD_RESET: "Reset password", DATA_EXPORTED: "Exported data", STATEMENT_IMPORTED: "Imported a statement", MODEL_RETRAINED: "Retrained the model", ACCOUNT_DELETED: "Deleted an account" };

export default function Admin() {
  const t = useT();
  const q = useGet<AdminOverview>("/api/admin/overview");
  const cats = useGet<Category[]>("/api/admin/categories");
  const [cat, setCat] = useState<Partial<Category> | null>(null);
  const retrain = useAction(() => api.post<{ categorizer: { corrections_used: number } }>("/api/admin/retrain"), { done: (r) => t("Model retrained with {n} corrections", { n: r.categorizer.corrections_used }) });
  const save = useAction((v: object) => (cat?.id ? api.put(`/api/admin/categories/${cat.id}`, v) : api.post("/api/admin/categories", v)), { done: "Category saved", quiet: true });
  return (
    <>
      <PageHead title={t("Admin")} text={t("Counts and model health. Nobody's transactions can be opened from here.")} />
      <Load q={q} height="h-96">{(d) => {
        const e = d.model?.evaluation;
        const rows = e ? [
          ["Sorting payments, known shops (macro F1)", e.categorization.known_merchants.keyword_rules, e.categorization.known_merchants.combined],
          ["Sorting payments, new shops (macro F1)", e.categorization.unseen_merchants.keyword_rules, e.categorization.unseen_merchants.combined],
          ["Forecast error in ₹ (MAE, lower is better)", e.forecasting.average_3_month.mae, e.forecasting.xgboost.mae],
          ["Unusual payments found (recall)", e.anomalies.z_score.recall, e.anomalies.used_in_app.recall],
          ["Alerts that were right (precision)", e.anomalies.z_score.precision, e.anomalies.used_in_app.precision],
        ] as const : [];
        return (
          <div className="grid items-start gap-4 lg:grid-cols-12">
            <dl className="flex flex-wrap gap-x-12 gap-y-4 lg:col-span-12">{([["People", d.users], ["Transactions", d.transactions], ["Category corrections", d.corrections]] as const).map(([l, n]) => <div key={l}><dt className="text-muted">{t(l)}</dt><dd className="num text-4xl">{n.toLocaleString("en-IN")}</dd></div>)}</dl>
            <Card className="lg:col-span-8">
              <CardTitle action={<Button size="sm" disabled={!d.mlOnline} busy={retrain.isPending} onClick={() => retrain.mutate(undefined)}><RefreshCw size={17} className={retrain.isPending ? "animate-spin" : ""} /> {t(retrain.isPending ? "Training" : "Retrain with corrections")}</Button>}>{t("Model health")}</CardTitle>
              {!d.model ? <p className="rounded-xl bg-warn-soft px-4 py-3 text-warn">{t("The ML service is not running. Start it to see the models.")}</p> : (
                <>
                  <p className="mb-4 text-muted">{t("Categorizer trained on {date} with {n} corrections from people.", { date: day(d.model.categorizer.trained_at, true), n: d.model.categorizer.corrections_used })}</p>
                  {e && <div className="overflow-x-auto"><table className="w-full"><thead className="text-muted"><tr><th className="pb-2 text-left font-medium">{t("Measured on made-up test data")}</th><th className="pb-2 pl-3 text-right font-medium">{t("Baseline")}</th><th className="pb-2 pl-3 text-right font-medium">Paisa</th></tr></thead><tbody>{rows.map(([l, a, b]) => <tr key={l} className="border-t"><td className="py-2">{t(l)}</td><td className="num tnum py-2 pl-3 text-right text-muted">{a}</td><td className="num tnum py-2 pl-3 text-right">{b}</td></tr>)}</tbody></table></div>}
                </>
              )}
            </Card>
            <Card className="lg:col-span-4"><CardTitle>{t("Activity")}</CardTitle><ul className="max-h-72 space-y-2 overflow-y-auto">{d.activity.map((a) => <li key={a.id} className="flex justify-between gap-3"><span>{t(ACTIONS[a.action] ?? a.action)} {a.userId && <span className="text-muted">#{a.userId}</span>}</span><span className="text-muted">{day(a.createdAt)}</span></li>)}</ul></Card>
          </div>
        );
      }}</Load>
      <Card className="mt-4"><CardTitle action={<Button variant="outline" size="sm" onClick={() => setCat({ type: "EXPENSE", icon: "tag", color: "teal" })}>{t("Add category")}</Button>}>{t("Built-in categories")}</CardTitle>
        <Load q={cats}>{(l) => <div className="flex flex-wrap gap-2">{l.map((c) => <button key={c.id} onClick={() => setCat(c)} className="flex items-center gap-2 rounded-xl border py-1.5 pr-3 pl-2 hover:bg-sunken"><Coin icon={c.icon} color={c.color} seed={c.id} size={32} /> {t(c.name)}</button>)}</div>}</Load></Card>
      {cat && <FormDialog open onClose={() => setCat(null)} title={cat.id ? t(cat.name!) : t("Add category")} description={cat.id ? t("Names stay the same because the model was trained with them.") : undefined} save="Save category" onSave={(v) => save.mutateAsync({ name: cat.name, type: cat.type, ...v })}
        schema={cat.id ? z.object({ icon: z.string(), color: z.string() }) : z.object({ name: name("Give the category a name.", 40), type: z.string(), icon: z.string(), color: z.string() })} values={{ name: cat.name ?? "", type: cat.type, icon: cat.icon, color: cat.color }}
        fields={[...(cat.id ? [] : [{ name: "name", label: "Name" }, { name: "type", label: "Used for", type: "select", options: [{ value: "EXPENSE", label: t("Spent") }, { value: "INCOME", label: t("Received") }] }] as FieldDef[]), { name: "color", label: "Colour", type: "color" }, { name: "icon", label: "Icon", type: "icon" }]} />}
    </>
  );
}
