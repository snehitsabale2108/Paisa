import { FileSpreadsheet, FileText } from "lucide-react";
import { useState } from "react";
import { MonthPicker } from "@/components/MonthPicker";
import { InAndOut } from "@/components/Charts";
import { Button } from "@/components/ui/button";
import { Card, CardTitle, Load, PageHead, Skeleton } from "@/components/ui/misc";
import { toast } from "@/components/ui/toast";
import { download } from "@/lib/api";
import { errorText, useGet } from "@/lib/data";
import { money, thisMonth } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { MonthRow, Summary } from "@/lib/types";
import { CategoryBars } from "./Dashboard";

export default function Reports() {
  const t = useT();
  const [month, setMonth] = useState(thisMonth());
  const [busy, setBusy] = useState("");
  const q = useGet<Summary>(`/api/analytics/summary?month=${month}`);
  const year = useGet<MonthRow[]>("/api/analytics/trends?months=12");
  const get = async (format: "pdf" | "xlsx") => {
    setBusy(format);
    try { await download(`/api/reports/monthly?month=${month}&format=${format}`, `paisa-${month}.${format}`); } catch (e) { toast(t(errorText(e)), "bad"); } finally { setBusy(""); }
  };
  return (
    <>
      <PageHead title={t("Reports")} text={t("Look back at a month, or save it as a file.")}>
        <MonthPicker month={month} onChange={setMonth} />
        <Button variant="outline" busy={busy === "pdf"} onClick={() => get("pdf")}><FileText size={18} /> PDF</Button>
        <Button variant="outline" busy={busy === "xlsx"} onClick={() => get("xlsx")}><FileSpreadsheet size={18} /> Excel</Button>
      </PageHead>
      <Load q={q} height="h-96">{(s) => (
        <>
          <dl className="mb-6 flex flex-wrap gap-x-12 gap-y-4">{([["Money in", s.income], ["Money out", s.expense], [s.net >= 0 ? "Kept" : "Overspent by", Math.abs(s.net)]] as const).map(([l, n]) => <div key={l}><dt className="text-muted">{t(l)}</dt><dd className="num text-4xl">{money(n)}</dd></div>)}</dl>
          <div className="grid gap-4 lg:grid-cols-12">
            <Card className="lg:col-span-5"><CardTitle>{t("Where it went")}</CardTitle><CategoryBars s={s} limit={20} /></Card>
            <div className="lg:col-span-7">{year.data ? <InAndOut tall rows={year.data} /> : <Skeleton className="h-80" />}</div>
          </div>
        </>
      )}</Load>
    </>
  );
}
