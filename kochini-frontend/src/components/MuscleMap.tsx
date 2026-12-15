// Front/back body map used to filter exercises by muscle (FIT-038)
// and to show worked muscles on an exercise page (FIT-036).
// Drawn on a 120×240 grid. Shapes are defined for the figure's right side (x < 60) and mirrored,
// so both sides always match; shapes marked `center` sit on the midline and are drawn once.
import clsx from "clsx";
import type { Muscle } from "../lib/types";

type Shape = { m: Muscle; d: string; center?: boolean };

const MIRROR = "translate(120 0) scale(-1 1)";

// Half silhouette from the neck down (mirrored for the other half); the head is an ellipse.
const BODY_HALF =
  "M60 33 L54 33 C54 39 53 43 49 45 C41 47 33 49 29 55 C25 61 25 70 26 80 C25 92 23 104 23 116 " +
  "C22 124 22 131 24 137 C26 140 29 140 30 137 C31 129 32 121 33 113 C35 104 37 96 38 89 " +
  "C38 101 38 113 38 125 C36 146 36 166 39 186 C38 200 38 214 40 229 C40 232 43 233 47 233 " +
  "L51 233 C52 216 53 201 53 189 C55 171 57 153 58 140 L60 140 Z";

const FRONT: Shape[] = [
  { m: "Shoulders", d: "M45 49 C37 50 31 54 29 62 C28 69 30 75 33 79 C35 70 39 62 47 57 Z" },
  { m: "Chest", d: "M58.5 52 L58.5 73 C51 77 43 76 38 70 C37 62 41 55 49 52.5 Z" },
  { m: "Biceps", d: "M29 82 C26 90 26 99 28 107 L35 106 C37 98 38 89 36 80 C34 79 31 80 29 82 Z" },
  { m: "Core", center: true, d: "M51 79 C56 80 64 80 69 79 L70 119 C67 127 53 127 50 119 Z" },
  { m: "Core", d: "M39 80 C42 81 45 81 48 80 L48 121 C45 120 42 117 41 113 C40 102 40 91 39 80 Z" },
  { m: "Quads", d: "M41 132 C38 146 38 165 42 182 C45 185 50 185 53 182 C55 166 57 150 57 138 C52 131 45 129 41 132 Z" },
  { m: "Calves", d: "M41 193 C39 203 40 214 43 225 L49 225 C51 214 52 203 51 193 C48 190 44 190 41 193 Z" },
];

const BACK: Shape[] = [
  { m: "Shoulders", d: "M45 49 C37 50 31 54 29 62 C28 69 30 75 33 79 C35 70 39 62 47 57 Z" },
  { m: "Back", d: "M58.5 46 L58.5 110 C52 107 45 99 41 88 C38 78 39 66 44 58 C48 52 53 48 58.5 46 Z" },
  { m: "Triceps", d: "M29 82 C26 90 26 99 28 107 L35 106 C37 98 38 89 36 80 C34 79 31 80 29 82 Z" },
  { m: "Glutes", d: "M58.5 116 L58.5 140 C52 145 43 143 40 135 C39 127 43 120 51 117 Z" },
  { m: "Hamstrings", d: "M41 147 C39 159 40 172 43 184 C46 186 50 186 53 184 C55 172 57 159 57 148 C52 145 46 144 41 147 Z" },
  { m: "Calves", d: "M40 192 C37 201 38 211 42 222 L50 222 C53 211 53 201 51 192 C48 188 43 188 40 192 Z" },
];

function Figure({ shapes, label, selected, highlight, secondary, onSelect }: {
  shapes: Shape[]; label: string; selected?: Muscle | null; highlight?: Muscle[]; secondary?: Muscle[]; onSelect?: (m: Muscle) => void;
}) {
  const groups = [...new Set(shapes.map((s) => s.m))];
  return (
    <figure className="flex flex-col items-center">
      <svg viewBox="0 0 120 240" className="h-56 w-auto" role={onSelect ? "group" : "img"} aria-label={`${label} view`}>
        {/* silhouette */}
        <g fill="#e7e9e4" stroke="#c9cec6" strokeWidth={1} strokeLinejoin="round">
          <ellipse cx={60} cy={20} rx={10.5} ry={12.5} />
          <path d={BODY_HALF} />
          <path d={BODY_HALF} transform={MIRROR} />
        </g>
        <path d="M60 34 V140" stroke="#e7e9e4" strokeWidth={2.2} />
        {groups.map((m) => {
          const on = selected === m || highlight?.includes(m);
          const sec = !on && secondary?.includes(m);
          const paths = shapes.filter((s) => s.m === m).flatMap((s) => (s.center ? [s.d] : [s.d, `${s.d}|m`]));
          const body = paths.map((d, i) => d.endsWith("|m")
            ? <path key={i} d={d.slice(0, -2)} transform={MIRROR} />
            : <path key={i} d={d} />);
          const cls = clsx("transition-colors", on ? "fill-brand" : sec ? "fill-[#9db3d8]" : "fill-[#c2c8bf]",
            onSelect && !on && "group-hover:fill-[#8fa6cf]");
          return onSelect ? (
            <g key={m} role="button" tabIndex={0} aria-pressed={selected === m} aria-label={m}
              className="group cursor-pointer outline-none [&:focus-visible>g]:stroke-iron"
              onClick={() => onSelect(m)} onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && (e.preventDefault(), onSelect(m))}>
              <title>{m}</title>
              <g className={cls} stroke="#ffffff" strokeWidth={1.2} strokeLinejoin="round">{body}</g>
            </g>
          ) : (
            <g key={m} className={cls} stroke="#ffffff" strokeWidth={1.2} strokeLinejoin="round"><title>{m}</title>{body}</g>
          );
        })}
      </svg>
      <figcaption className="mt-1 text-xs font-semibold uppercase tracking-wide text-steel">{label}</figcaption>
    </figure>
  );
}

export function MuscleMap(p: { selected?: Muscle | null; highlight?: Muscle[]; secondary?: Muscle[]; onSelect?: (m: Muscle) => void }) {
  return (
    <div>
      <div className="flex justify-center gap-3">
        <Figure shapes={FRONT} label="Front" {...p} />
        <Figure shapes={BACK} label="Back" {...p} />
      </div>
      {p.onSelect && <p className="mt-2 text-center text-sm text-steel" aria-live="polite">{p.selected ? <>Showing <span className="font-semibold text-ink">{p.selected}</span></> : "Tap a muscle"}</p>}
    </div>
  );
}
