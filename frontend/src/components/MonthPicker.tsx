import { ChevronLeft, ChevronRight } from "lucide-react";
import { monthName, shiftMonth, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import { Button } from "./ui/button";

export function MonthPicker({ month, onChange, max = thisMonth() }: { month: string; onChange: (m: string) => void; max?: string }) {
  const t = useT();
  return (
    <div className="flex items-center rounded-xl border bg-surface">
      <Button variant="ghost" size="icon" aria-label={t("Previous month")} onClick={() => onChange(shiftMonth(month, -1))}><ChevronLeft size={19} /></Button>
      <span className="min-w-32 text-center font-medium" aria-live="polite">{monthName(month)}</span>
      <Button variant="ghost" size="icon" aria-label={t("Next month")} disabled={month >= max} onClick={() => onChange(shiftMonth(month, 1))}><ChevronRight size={19} /></Button>
    </div>
  );
}
