import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm, type FieldValues } from "react-hook-form";
import type { ZodType } from "zod";
import { Coin } from "./Coin";
import { Button } from "./ui/button";
import { Dialog } from "./ui/dialog";
import { Field, Input, Select } from "./ui/field";
import { Switch } from "./ui/misc";
import { ApiError } from "@/lib/api";
import { cn } from "@/lib/cn";
import { errorText } from "@/lib/data";
import { COLORS, ICONS } from "@/lib/icons";
import { useT } from "@/lib/i18n";

export interface FieldDef {
  name: string; label: string; type?: "text" | "money" | "number" | "date" | "select" | "switch" | "icon" | "color" | "password" | "email";
  options?: { value: string | number; label: string }[]; placeholder?: string; hint?: string; half?: boolean; autoComplete?: string;
}

/** One form for every "add" and "edit" window, so they all behave the same. */
export function FormDialog({ open, onClose, title, description, fields, schema, values, save, onSave, onDelete, deleteLabel }: {
  open: boolean; onClose: () => void; title: string; description?: string; fields: FieldDef[]; schema: ZodType<any, any>; values: FieldValues;
  save: string; onSave: (v: any) => Promise<unknown>; onDelete?: () => void; deleteLabel?: string;
}) {
  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()} title={title} description={description}>
      <Fields focus {...{ fields, schema, values, save, onDelete, deleteLabel }} onSave={async (v) => { await onSave(v); onClose(); }} />
    </Dialog>
  );
}

export function Fields({ fields, schema, values, save, onSave, onDelete, deleteLabel, focus }: {
  focus?: boolean; fields: FieldDef[]; schema: ZodType<any, any>; values: FieldValues; save: string; onSave: (v: any) => Promise<unknown>; onDelete?: () => void; deleteLabel?: string;
}) {
  const t = useT();
  const [problem, setProblem] = useState<string | null>(null);
  const form = useForm<FieldValues>({ resolver: zodResolver(schema) as never, defaultValues: values });
  const errors = form.formState.errors;
  const submit = form.handleSubmit(async (v) => {
    setProblem(null);
    try {
      await onSave(v);
    } catch (e) {
      const known = e instanceof ApiError ? Object.entries(e.fields).filter(([k]) => fields.some((f) => f.name === k)) : [];
      known.forEach(([k, m]) => form.setError(k, { message: m }));
      if (!known.length) setProblem(errorText(e));
    }
  });
  return (
    <form onSubmit={submit} noValidate className="grid grid-cols-2 gap-4">
      {fields.map((f, i) => {
        const err = errors[f.name]?.message as string | undefined;
        const value = form.watch(f.name);
        const change = (v: unknown) => form.setValue(f.name, v, { shouldDirty: true });
        if (f.type === "switch") {
          return <div key={f.name} className="col-span-2 flex items-center justify-between gap-4"><div><p className="font-medium">{t(f.label)}</p>{f.hint && <p className="text-[0.95rem] text-muted">{t(f.hint)}</p>}</div><Switch label={t(f.label)} checked={!!value} onChange={change} /></div>;
        }
        if (f.type === "icon" || f.type === "color") {
          return (
            <fieldset key={f.name} className="col-span-2">
              <legend className="mb-1 font-medium">{t(f.label)}</legend>
              <div className="flex flex-wrap gap-1">
                {(f.type === "icon" ? Object.keys(ICONS) : COLORS).map((o, n) => (
                  <button key={o} type="button" aria-label={o} aria-pressed={value === o} onClick={() => change(o)} className={cn("rounded-xl p-1", value === o ? "bg-brand-soft ring-2 ring-brand" : "hover:bg-sunken")}>
                    <Coin size={34} seed={f.type === "color" ? 2 : n} icon={f.type === "icon" ? o : (form.watch("icon") as string)} color={f.type === "color" ? o : ((form.watch("color") as string) ?? "teal")} />
                  </button>
                ))}
              </div>
            </fieldset>
          );
        }
        return (
          <Field key={f.name} label={t(f.label)} error={err && t(err)} hint={f.hint && t(f.hint)} className={f.half ? "col-span-1" : "col-span-2"}>
            {(p) => f.type === "select" ? (
              <Select {...p} {...form.register(f.name)}>{f.options!.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}</Select>
            ) : f.type === "money" ? (
              <div className="relative"><span className="pointer-events-none absolute inset-y-0 left-3 grid place-items-center text-muted">₹</span>
                <Input {...p} {...form.register(f.name)} inputMode="decimal" autoComplete="off" autoFocus={focus && i === 0} className="pl-8" placeholder={f.placeholder} /></div>
            ) : (
              <Input {...p} {...form.register(f.name)} type={f.type ?? "text"} step={f.type === "number" ? "any" : undefined} autoComplete={f.autoComplete ?? "off"} autoFocus={focus && i === 0} placeholder={f.placeholder && t(f.placeholder)} />
            )}
          </Field>
        );
      })}
      {problem && <p role="alert" className="col-span-2 rounded-xl bg-bad-soft px-3 py-2 text-bad">{t(problem)}</p>}
      <div className="col-span-2 mt-1 flex items-center gap-2">
        {onDelete && <Button variant="danger" onClick={onDelete}>{deleteLabel ?? t("Delete")}</Button>}
        <Button type="submit" busy={form.formState.isSubmitting} className="ml-auto min-w-32 flex-1">{t(save)}</Button>
      </div>
    </form>
  );
}
