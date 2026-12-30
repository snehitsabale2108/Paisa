import { useSyncExternalStore } from "react";

export type Theme = "light" | "dark" | "system";
const listeners = new Set<() => void>();
const media = window.matchMedia("(prefers-color-scheme: dark)");

export function getTheme(): Theme {
  try { return (localStorage.getItem("paisa-theme") as Theme) || "system"; } catch { return "system"; }
}
function apply() {
  const t = getTheme();
  document.documentElement.dataset.theme = t === "dark" || (t === "system" && media.matches) ? "dark" : "light";
  listeners.forEach((l) => l());
}
export function setTheme(t: Theme) {
  try { localStorage.setItem("paisa-theme", t); } catch { /* private window: the choice lasts until reload */ }
  apply();
}
media.addEventListener("change", apply);
export const useTheme = () => useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, getTheme);
