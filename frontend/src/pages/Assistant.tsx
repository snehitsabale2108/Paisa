import { SendHorizontal } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { Logo } from "@/components/Coin";
import { Button } from "@/components/ui/button";
import { PageHead, Spinner } from "@/components/ui/misc";
import { api } from "@/lib/api";
import { errorText } from "@/lib/data";
import { money } from "@/lib/format";
import { useT } from "@/lib/i18n";
import type { Answer } from "@/lib/types";

const IDEAS = ["How much did I spend on food last month?", "Where did my money go this month?", "How much can I spend today?", "Which bills are due?", "What was my biggest expense last month?", "What will I spend next month?"];
type Turn = { id: number; q: string; a?: Answer; error?: string };

export default function Assistant() {
  const t = useT();
  const [turns, setTurns] = useState<Turn[]>([]);
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  useEffect(() => { if (turns.length) end.current?.scrollIntoView({ block: "end", behavior: "smooth" }); }, [turns]);

  async function ask(q: string) {
    if (!q.trim() || busy) return;
    const id = Date.now();
    setText("");
    setBusy(true);
    setTurns((x) => [...x, { id, q: q.trim() }]);
    const patch = (p: Partial<Turn>) => setTurns((x) => x.map((i) => (i.id === id ? { ...i, ...p } : i)));
    try { patch({ a: await api.post<Answer>("/api/assistant/chat", { message: q.trim() }) }); } catch (e) { patch({ error: errorText(e) }); } finally { setBusy(false); }
  }

  return (
    <div className="mx-auto flex min-h-[calc(100dvh-13rem)] max-w-3xl flex-col lg:min-h-[calc(100dvh-8.5rem)]">
      <PageHead title={t("Ask Paisa")} text={t("Ask about your own money. Every number is added up from your records, never guessed.")} />
      <div className="flex-1 space-y-6" aria-live="polite">
        {!turns.length && <div className="grid gap-2 sm:grid-cols-2">{IDEAS.map((i) => <button key={i} onClick={() => ask(i)} className="min-h-14 rounded-2xl border bg-surface px-4 py-3 text-left font-medium hover:bg-brand-soft">{t(i)}</button>)}</div>}
        {turns.map((x) => (
          <div key={x.id} className="space-y-3">
            <p className="ml-auto w-fit max-w-[85%] rounded-2xl rounded-br-md bg-brand px-4 py-2.5 text-brand-ink">{x.q}</p>
            <div className="flex gap-3"><span className="mt-1 shrink-0"><Logo size={32} /></span>
              <div className="min-w-0 flex-1 rounded-2xl rounded-tl-md border bg-surface px-4 py-3">
                {x.error ? <p className="text-bad">{t(x.error)}</p> : !x.a ? <Spinner size={24} /> : <Reply a={x.a} ask={ask} />}
              </div>
            </div>
          </div>
        ))}
        <div ref={end} className="scroll-mb-40" />
      </div>
      <form onSubmit={(e) => { e.preventDefault(); void ask(text); }} className="sticky bottom-20 mt-6 flex gap-2 rounded-2xl border bg-surface p-2 shadow-lg lg:bottom-6">
        <input aria-label={t("Your question")} value={text} maxLength={300} onChange={(e) => setText(e.target.value)} placeholder={t("How much did I spend on food in November?")} className="min-w-0 flex-1 bg-transparent px-3 placeholder:text-muted/70 focus-visible:outline-none" />
        <Button type="submit" size="icon" disabled={!text.trim() || busy} aria-label={t("Send")}><SendHorizontal size={19} /></Button>
      </form>
    </div>
  );
}

function Reply({ a, ask }: { a: Answer; ask: (q: string) => void }) {
  const t = useT();
  return (
    <>
      <p className="text-lg">{a.text}</p>
      {a.rows.length > 0 && <table className="mt-3 w-full"><tbody>{a.rows.map((r, i) => <tr key={i} className="border-t"><td className="py-1.5 pr-3">{t(r.label)}</td><td className="py-1.5 pr-3 text-right text-muted">{r.detail}</td><td className="num tnum py-1.5 text-right">{money(r.amount)}</td></tr>)}</tbody></table>}
      {a.ideas.length > 0 && <div className="mt-3 flex flex-wrap gap-2">{a.ideas.map((i) => <Button key={i} variant="outline" size="sm" className="h-auto text-left whitespace-normal" onClick={() => ask(i)}>{t(i)}</Button>)}</div>}
      {a.link && <Link to={a.link} className="mt-2 inline-block font-medium text-brand">{t("Show me")}</Link>}
    </>
  );
}
