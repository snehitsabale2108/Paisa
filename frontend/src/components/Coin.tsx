import { Tag } from "lucide-react";
import { ICONS } from "@/lib/icons";
import { cn } from "@/lib/cn";

/** Outlines borrowed from India's old paise coins: round, scalloped, hexagonal, square and twelve-sided. */
function outline(n: number, depth: number, power: number, turn = 0) {
  const pts: string[] = [];
  for (let i = 0; i < 180; i++) {
    const a = (i / 180) * Math.PI * 2;
    const r = 23.5 * (1 - depth * Math.pow(Math.abs(Math.sin((n * (a - turn)) / 2)), power));
    pts.push(`${(24 + r * Math.cos(a)).toFixed(2)} ${(24 + r * Math.sin(a)).toFixed(2)}`);
  }
  return `M${pts.join("L")}Z`;
}
const SHAPES = [
  outline(8, 0.11, 1.6),
  outline(6, 0.12, 2, Math.PI / 6),
  outline(1, 0, 1),
  outline(4, 0.2, 2, Math.PI / 4),
  outline(12, 0.07, 1.4),
];
export const SCALLOP = SHAPES[0];

export function Coin({ icon, color = "slate", seed = 0, size = 44, className }: { icon?: string; color?: string; seed?: number; size?: number; className?: string }) {
  const Icon = (icon && ICONS[icon]) || Tag;
  return (
    <span className={cn("relative inline-grid shrink-0 place-items-center", className)} style={{ width: size, height: size }} aria-hidden>
      <svg viewBox="0 0 48 48" className="absolute inset-0 size-full">
        <path d={SHAPES[Math.abs(seed) % SHAPES.length]} fill={`var(--c-${color}-bg, var(--c-slate-bg))`} />
      </svg>
      <Icon className="relative" size={size * 0.46} strokeWidth={2} style={{ color: `var(--c-${color}, var(--c-slate))` }} />
    </span>
  );
}

export function Logo({ size = 36 }: { size?: number }) {
  return (
    <svg viewBox="0 0 48 48" width={size} height={size} aria-hidden>
      <path d={SCALLOP} fill="#f5a81c" />
      <circle cx="24" cy="24" r="16.5" fill="none" stroke="#7a4c00" strokeOpacity=".35" strokeWidth="1.2" />
      <path d="M16.5 15h15M16.5 20.5h15M16.5 15h5.2c8.2 0 8.2 11 0 11h-5.2L28 34.5" fill="none" stroke="#3b2500" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

/** Fine woven rings, as printed on banknotes. Drawn once and used only on the large panels. */
const ROSETTE = (() => {
  const ring = (radius: number, wave: number, petals: number, lines: number) => Array.from({ length: lines }, (_, k) => {
    const shift = (k / lines) * Math.PI * 2;
    const pts: string[] = [];
    for (let i = 0; i < 540; i++) {
      const a = (i / 540) * Math.PI * 2;
      const r = radius + wave * Math.sin(petals * a + shift);
      pts.push(`${(200 + r * Math.cos(a)).toFixed(1)} ${(200 + r * Math.sin(a)).toFixed(1)}`);
    }
    return `M${pts.join("L")}Z`;
  });
  return [...ring(172, 24, 18, 8), ...ring(120, 24, 12, 8), ...ring(68, 22, 8, 8), ...ring(24, 14, 6, 5)];
})();
export function Rosette({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 400 400" className={cn("pointer-events-none absolute", className)} aria-hidden>
      {ROSETTE.map((d, i) => <path key={i} d={d} fill="none" stroke="currentColor" strokeWidth=".7" />)}
    </svg>
  );
}
