import { CircleAlert, CircleCheck } from "lucide-react";
import { useSyncExternalStore } from "react";

interface Item { id: number; text: string; tone: "good" | "bad"; action?: { label: string; run: () => void } }
let items: Item[] = [];
let next = 1;
const listeners = new Set<() => void>();
const set = (v: Item[]) => { items = v; listeners.forEach((l) => l()); };

export function toast(text: string, tone: Item["tone"] = "good", action?: Item["action"]) {
  const id = next++;
  set([...items.slice(-2), { id, text, tone, action }]);
  setTimeout(() => set(items.filter((i) => i.id !== id)), action || tone === "bad" ? 7000 : 4000);
}

export function Toaster() {
  const list = useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => items);
  return (
    <div role="status" aria-live="polite" className="pointer-events-none fixed inset-x-0 top-4 z-[60] flex flex-col items-center gap-2 px-4">
      {list.map((i) => (
        <div key={i.id} className="pointer-events-auto flex max-w-md animate-[pop_.2s_ease-out] items-center gap-3 rounded-2xl bg-panel px-4 py-3 text-white shadow-lg">
          {i.tone === "good" ? <CircleCheck size={20} className="shrink-0 text-marigold" /> : <CircleAlert size={20} className="shrink-0 text-marigold" />}
          <span>{i.text}</span>
          {i.action && <button className="font-semibold text-marigold underline underline-offset-4" onClick={() => { i.action!.run(); set(items.filter((x) => x.id !== i.id)); }}>{i.action.label}</button>}
        </div>
      ))}
    </div>
  );
}
