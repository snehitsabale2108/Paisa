import { Download, Pencil, Plus } from "lucide-react";
import { useState } from "react";
import { z } from "zod";
import { Coin } from "@/components/Coin";
import { Fields, FormDialog, type FieldDef } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Segmented } from "@/components/ui/field";
import { Card, PageHead } from "@/components/ui/misc";
import { toast } from "@/components/ui/toast";
import { api, download } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorText, useAction, useCategories } from "@/lib/data";
import { useT } from "@/lib/i18n";
import { name, password } from "@/lib/schemas";
import { setTheme, useTheme, type Theme } from "@/lib/theme";
import type { Category, Lang, User } from "@/lib/types";

export default function Settings() {
  const t = useT();
  const { user, setUser, logout } = useAuth();
  const u = user!;
  const theme = useTheme();
  const { list } = useCategories();
  const own = list.filter((c) => c.userId);
  const [cat, setCat] = useState<Partial<Category> | null>(null);
  const [bye, setBye] = useState(false);
  const profile = useAction((v: object) => api.put<User>("/api/me", v), { done: "Settings saved", quiet: true, after: setUser });
  const pass = useAction((v: object) => api.post("/api/me/password", v), { done: "Password changed", quiet: true, after: () => setUser({ ...u, hasPassword: true }) });
  const saveCat = useAction((v: object) => (cat?.id ? api.put(`/api/categories/${cat.id}`, v) : api.post("/api/categories", v)), { done: "Category saved", quiet: true });
  const dropCat = useAction((id: number) => api.del(`/api/categories/${id}`), { done: "Category deleted", after: () => setCat(null) });
  const demo = u.email === "demo@paisa.app";
  return (
    <>
      <PageHead title={t("Settings")} text={u.email} />
      <div className="grid items-start gap-4 lg:grid-cols-2">
        <Card>
          <h2 className="mb-4 text-lg">{t("You")}</h2>
          <Fields key={u.language} save="Save changes" onSave={(v) => profile.mutateAsync(v)} schema={z.object({ name: name("Enter your name.", 80), language: z.string(), emailReminders: z.boolean() })} values={{ name: u.name, language: u.language, emailReminders: u.emailReminders }}
            fields={[{ name: "name", label: "Your name" }, { name: "language", label: "Language", type: "select", options: [{ value: "en", label: "English" }, { value: "hi", label: "हिन्दी" }, { value: "mr", label: "मराठी" }] satisfies { value: Lang; label: string }[] }, { name: "emailReminders", label: "Email me before bills are due", type: "switch" }]} />
        </Card>
        <Card>
          <h2 className="mb-4 text-lg">{t("Look")}</h2>
          <Segmented<Theme> label={t("Look")} value={theme} onChange={setTheme} options={[{ value: "light", label: t("Light") }, { value: "dark", label: t("Dark") }, { value: "system", label: t("Same as device") }]} />
          <h2 className="mt-8 mb-4 text-lg">{t("Password")}</h2>
          {demo ? <p className="text-muted">{t("The sample account has no password.")}</p> : (
            <Fields key={String(u.hasPassword)} save="Change password" onSave={(v) => pass.mutateAsync(v)} schema={z.object({ current: z.string(), next: password })} values={{ current: "", next: "" }}
              fields={[...(u.hasPassword ? [{ name: "current", label: "Current password", type: "password", autoComplete: "current-password", half: true } as FieldDef] : []), { name: "next", label: "New password", type: "password", autoComplete: "new-password", half: u.hasPassword }]} />
          )}
        </Card>
        <Card>
          <div className="mb-3 flex items-center justify-between"><h2 className="text-lg">{t("Your own categories")}</h2><Button variant="outline" size="sm" onClick={() => setCat({ type: "EXPENSE", icon: "tag", color: "teal" })}><Plus size={17} /> {t("New")}</Button></div>
          {own.length ? <ul>{own.map((c) => <li key={c.id} className="flex items-center gap-3 py-1.5"><Coin icon={c.icon} color={c.color} seed={c.id} size={38} /><span className="flex-1">{c.name} <span className="text-muted">{t(c.type === "INCOME" ? "Received" : "Spent")}</span></span><Button variant="ghost" size="iconSm" aria-label={t("Edit {name}", { name: c.name })} onClick={() => setCat(c)}><Pencil size={17} /></Button></li>)}</ul> : <p className="text-muted">{t("Add one if the {n} built-in categories do not fit.", { n: list.length })}</p>}
        </Card>
        <Card>
          <h2 className="mb-1 text-lg">{t("Your data")}</h2>
          <p className="mb-4 text-muted">{t("It belongs to you. Take a copy or remove everything at any time.")}</p>
          <div className="flex flex-wrap gap-2"><Button variant="outline" onClick={() => download("/api/me/export", "paisa-data.json").catch((e) => toast(t(errorText(e)), "bad"))}><Download size={18} /> {t("Download my data")}</Button>{!demo && <Button variant="danger" onClick={() => setBye(true)}>{t("Delete my account")}</Button>}</div>
        </Card>
      </div>
      {cat && <FormDialog open onClose={() => setCat(null)} title={t(cat.id ? "Edit category" : "New category")} save="Save category" onSave={(v) => saveCat.mutateAsync(v)} onDelete={cat.id ? () => dropCat.mutate(cat.id!) : undefined}
        schema={z.object({ name: name("Give the category a name.", 40), type: z.string(), icon: z.string(), color: z.string() })} values={{ name: cat.name ?? "", type: cat.type, icon: cat.icon, color: cat.color }}
        fields={[{ name: "name", label: "Name", placeholder: "Pets" }, ...(cat.id ? [] : [{ name: "type", label: "Used for", type: "select", options: [{ value: "EXPENSE", label: t("Spent") }, { value: "INCOME", label: t("Received") }] } as FieldDef]), { name: "color", label: "Colour", type: "color" }, { name: "icon", label: "Icon", type: "icon" }]} />}
      <Dialog open={bye} onOpenChange={setBye} title={t("Delete your account?")} description={t("All your transactions, budgets, goals and receipts are deleted. This cannot be undone.")}>
        {bye && <Fields save="Delete everything" onSave={async (v) => { await api.del("/api/me", v); await logout(); toast(t("Your account and data are deleted.")); }} schema={z.object({ password: z.string(), confirm: z.string() })} values={{ password: "", confirm: "" }}
          fields={[u.hasPassword ? { name: "password", label: "Password", type: "password", autoComplete: "current-password" } : { name: "confirm", label: "Type your email address to confirm" }]} />}
      </Dialog>
    </>
  );
}
