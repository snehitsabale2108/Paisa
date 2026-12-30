import { X } from "lucide-react";
import { Dialog as D } from "radix-ui";
import type { ReactNode } from "react";
import { cn } from "@/lib/cn";
import { useT } from "@/lib/i18n";

/** A sheet from the bottom on phones, a centred window on larger screens. */
export function Dialog({ open, onOpenChange, title, description, children, wide }: { open: boolean; onOpenChange: (o: boolean) => void; title: string; description?: string; children: ReactNode; wide?: boolean }) {
  const t = useT();
  return (
    <D.Root open={open} onOpenChange={onOpenChange}>
      <D.Portal>
        <D.Overlay className="fixed inset-0 z-40 animate-[fade_.15s] bg-black/45" />
        <D.Content
          {...(description ? {} : { "aria-describedby": undefined })}
          className={cn(
            "fixed inset-x-0 bottom-0 z-50 max-h-[92dvh] animate-[pop_.2s_ease-out] overflow-y-auto rounded-t-3xl bg-surface p-5 pb-[max(1.25rem,env(safe-area-inset-bottom))] outline-none",
            "sm:inset-0 sm:m-auto sm:h-fit sm:rounded-3xl sm:p-6", wide ? "sm:max-w-2xl" : "sm:max-w-md",
          )}
        >
          <div className="mb-4 flex items-start justify-between gap-4">
            <div>
              <D.Title className="text-xl">{title}</D.Title>
              {description && <D.Description className="mt-1 text-muted">{description}</D.Description>}
            </div>
            <D.Close className="-mt-1 -mr-1 grid size-10 shrink-0 place-items-center rounded-xl text-muted hover:bg-sunken" aria-label={t("Close")}><X size={20} /></D.Close>
          </div>
          {children}
        </D.Content>
      </D.Portal>
    </D.Root>
  );
}
