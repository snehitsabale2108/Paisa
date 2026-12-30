import { cva, type VariantProps } from "class-variance-authority";
import { Slot } from "radix-ui";
import type { ComponentProps } from "react";
import { cn } from "@/lib/cn";

const styles = cva(
  "inline-flex items-center justify-center gap-2 rounded-xl font-semibold whitespace-nowrap transition-colors disabled:opacity-50 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        primary: "bg-brand text-brand-ink hover:brightness-110",
        accent: "bg-marigold text-marigold-ink hover:brightness-105",
        outline: "border bg-surface text-ink hover:bg-sunken",
        ghost: "text-ink hover:bg-sunken",
        danger: "bg-bad-soft text-bad hover:brightness-95",
      },
      size: { md: "min-h-11 px-4 py-2", sm: "min-h-9 px-3 py-1 text-[0.95rem]", icon: "size-11", iconSm: "size-9" },
    },
    defaultVariants: { variant: "primary", size: "md" },
  },
);

export function Button({ className, variant, size, asChild, busy, children, ...props }: ComponentProps<"button"> & VariantProps<typeof styles> & { asChild?: boolean; busy?: boolean }) {
  const C = asChild ? Slot.Root : "button";
  return (
    <C type={asChild ? undefined : "button"} aria-busy={busy || undefined} {...props} disabled={busy || props.disabled} className={cn(styles({ variant, size }), className)}>
      {children}
    </C>
  );
}
