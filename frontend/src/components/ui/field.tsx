import { useId, type ComponentProps, type ReactNode } from "react";
import { cn } from "@/lib/cn";

const box = "w-full min-h-11 rounded-xl border border-line bg-surface px-3 py-2 text-ink placeholder:text-muted/70 aria-invalid:border-bad";

export const Input = ({ className, ...p }: ComponentProps<"input">) => <input {...p} className={cn(box, className)} />;
export const Select = ({ className, ...p }: ComponentProps<"select">) => <select {...p} className={cn(box, "pr-8", className)} />;

export function Field({ label, error, hint, children, className }: { label: string; error?: string; hint?: string; className?: string; children: (p: { id: string; "aria-invalid"?: boolean; "aria-describedby"?: string }) => ReactNode }) {
  const id = useId();
  const note = error ?? hint;
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1 block font-medium">{label}</label>
      {children({ id, "aria-invalid": error ? true : undefined, "aria-describedby": note ? `${id}-note` : undefined })}
      {note && <p id={`${id}-note`} className={cn("mt-1 text-[0.95rem]", error ? "text-bad" : "text-muted")}>{note}</p>}
    </div>
  );
}

export function Segmented<V extends string>({ value, onChange, options, label }: { value: V; onChange: (v: V) => void; options: { value: V; label: string }[]; label: string }) {
  return (
    <div role="radiogroup" aria-label={label} className="flex rounded-xl bg-sunken p-1">
      {options.map((o) => (
        <button key={o.value} type="button" role="radio" aria-checked={value === o.value} onClick={() => onChange(o.value)}
          className={cn("min-h-9 flex-1 rounded-lg px-3 font-medium text-muted transition-colors", value === o.value && "bg-surface text-ink shadow-sm")}>
          {o.label}
        </button>
      ))}
    </div>
  );
}
