import { ArrowRightLeft, Paperclip, Sparkles, TrendingUp } from "lucide-react";
import { useNavigate } from "react-router";
import { useAccounts, useCategories } from "@/lib/data";
import { day, money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { Transaction } from "@/lib/types";
import { Coin } from "./Coin";
import { openTransaction } from "./TransactionDialog";

export function TransactionRow({ x, showDate }: { x: Transaction; showDate?: boolean }) {
  const t = useT();
  const navigate = useNavigate();
  const { byId } = useCategories();
  const accounts = useAccounts().data;
  const account = (id: number | null) => accounts?.find((a) => a.id === id)?.name ?? "";
  const c = x.categoryId ? byId.get(x.categoryId) : undefined;
  const moved = x.type === "TRANSFER";
  const invested = moved && !x.toAccountId; // money put into an investment, or taken out when the amount is negative
  const back = invested && x.amount < 0;
  const title = invested ? t(back ? "Taken out of {name}" : "Invested in {name}", { name: x.merchant ?? "" })
    : moved ? t("Moved to {name}", { name: account(x.toAccountId) }) : (x.merchant ?? x.note ?? t(c?.name ?? "Payment"));
  const Icon = invested ? TrendingUp : ArrowRightLeft;
  return (
    <button onClick={() => (invested ? navigate("/investments") : openTransaction(x))} className="flex w-full items-center gap-3 rounded-xl px-2 py-2 text-left hover:bg-sunken">
      {moved ? <span className="grid size-11 shrink-0 place-items-center text-muted"><Icon size={20} /></span> : <Coin icon={c?.icon ?? "tag"} color={c?.color} seed={c?.id} />}
      <span className="min-w-0 flex-1">
        <span className="flex items-center gap-1.5 truncate font-medium">{title}
          {x.receiptFile && <Paperclip size={14} className="shrink-0 text-muted" aria-label={t("Receipt photo")} />}</span>
        <span className="flex items-center gap-1 truncate text-[0.95rem] text-muted">
          {moved ? t(back ? "To {name}" : "From {name}", { name: account(x.accountId) }) : c ? <>{x.categorySource === "AI" && <Sparkles size={13} className="shrink-0" aria-label={t("Sorted automatically")} />}{t(c.name)}</> : t("Uncategorized")}
          {showDate ? `, ${day(x.txnDate)}` : moved ? "" : `, ${account(x.accountId)}`}
        </span>
      </span>
      <span className={`num tnum text-lg ${x.type === "INCOME" ? "text-good" : moved ? "text-muted" : ""}`}>{x.type === "INCOME" || back ? "+" : ""}{money(Math.abs(x.amount))}</span>
    </button>
  );
}
