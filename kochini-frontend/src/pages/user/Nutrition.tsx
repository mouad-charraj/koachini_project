// FIT-051..059 food search, detail, custom food, diary by meal, daily macros, portions, goals vs intake,
// copy previous day; FIT-060 barcode lookup; FIT-174 CSV export.
// Data: nutrition-service (/api/foods, /api/diary, /api/nutrition/goals). Food photos and packaged products
// come from Open Food Facts.
import { ChevronLeft, ChevronRight, Copy, Download, ImageOff, Plus, ScanBarcode, Search, Trash2 } from "lucide-react";
import { useEffect, useMemo, useState, type FormEvent } from "react";
import { Button, Chip, Field, Input, Meter, Modal, PageHeader, Select } from "../../components/ui";
import { ApiError, del, get, patch, post } from "../../lib/api";
import { errorMessage } from "../../lib/auth";
import { addDays, fmtDay, round, scaleFood, toDay } from "../../lib/format";
import type { DiaryEntry, Food, MealSlot, NutritionGoals } from "../../lib/types";
import { useApi } from "../../lib/useApi";

const SLOTS: MealSlot[] = ["Breakfast", "Lunch", "Dinner", "Snacks"];
const NO_GOALS: NutritionGoals = { kcal: 0, protein: 0, carbs: 0, fat: 0 };

export function Nutrition() {
  const today = toDay(new Date());
  const [day, setDay] = useState(today);
  const diary = useApi(() => get<DiaryEntry[]>(`/diary?date=${day}`), [day]);
  const goalsReq = useApi(() => get<NutritionGoals>("/nutrition/goals"), []);
  const entries = diary.data ?? [];
  const goals = goalsReq.data ?? NO_GOALS;

  const [adding, setAdding] = useState<MealSlot | null>(null);
  const [picked, setPicked] = useState<Food | null>(null);
  const [qty, setQty] = useState(100);
  const [customOpen, setCustomOpen] = useState(false);
  const [barcodeOpen, setBarcodeOpen] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const flash = (m: string) => { setToast(m); setTimeout(() => setToast(null), 3000); };
  const setEntries = (f: (l: DiaryEntry[]) => DiaryEntry[]) => diary.setData((l) => f(l ?? []));

  const t = useMemo(() => entries.reduce((a, m) => { const s = scaleFood(m.food, m.qty); return { kcal: a.kcal + s.kcal, protein: a.protein + s.protein, carbs: a.carbs + s.carbs, fat: a.fat + s.fat }; }, { kcal: 0, protein: 0, carbs: 0, fat: 0 }), [entries]);

  const open = (slot: MealSlot) => { setAdding(slot); setPicked(null); };
  // Close the add dialog and forget the picked food together, so the detail view never renders without a meal.
  const closeAdd = () => { setAdding(null); setPicked(null); };
  const choose = (f: Food) => { setPicked(f); setQty(f.per); };

  async function add() {
    if (!picked || !adding) return;
    try {
      const e = await post<DiaryEntry>("/diary", { date: day, slot: adding, foodId: picked.id, qty });
      setEntries((l) => [...l, e]);
      flash(`Added ${picked.name} to ${adding.toLowerCase()}.`);
      closeAdd();
    } catch (e) { flash(errorMessage(e)); }
  }

  async function saveQty(e: DiaryEntry) {
    if (e.qty <= 0) return;
    try { await patch(`/diary/${e.id}`, { qty: e.qty }); } catch (err) { flash(errorMessage(err)); diary.reload(); }
  }

  async function remove(e: DiaryEntry) {
    setEntries((l) => l.filter((x) => x.id !== e.id));
    try { await del(`/diary/${e.id}`); } catch (err) { flash(errorMessage(err)); diary.reload(); }
  }

  async function copyYesterday(slot: MealSlot) {
    try {
      const copied = await post<DiaryEntry[]>("/diary/copy", { from: addDays(day, -1), to: day, slot });
      setEntries((l) => [...l, ...copied]);
      flash(copied.length ? `Copied ${copied.length} item${copied.length > 1 ? "s" : ""} from yesterday's ${slot.toLowerCase()}.` : `Nothing logged at ${slot.toLowerCase()} yesterday.`);
    } catch (e) { flash(errorMessage(e)); }
  }

  function exportCsv() {
    const rows = [["date", "meal", "food", "qty", "kcal", "protein_g", "carbs_g", "fat_g"], ...entries.map((m) => { const s = scaleFood(m.food, m.qty); return [day, m.slot, `"${m.food.name.replace(/"/g, '""')}"`, `${m.qty}${m.food.unit}`, round(s.kcal), round(s.protein, 1), round(s.carbs, 1), round(s.fat, 1)]; })];
    const url = URL.createObjectURL(new Blob([rows.map((r) => r.join(",")).join("\n")], { type: "text/csv" }));
    const a = document.createElement("a"); a.href = url; a.download = `food-diary-${day}.csv`; a.click(); URL.revokeObjectURL(url);
  }

  const macros = [
    { key: "protein", label: "Protein", value: t.protein, goal: goals.protein, color: "var(--plate-red)" },
    { key: "carbs", label: "Carbs", value: t.carbs, goal: goals.carbs, color: "var(--plate-yellow)" },
    { key: "fat", label: "Fat", value: t.fat, goal: goals.fat, color: "var(--plate-green)" },
  ];

  return (
    <div>
      <PageHeader title="Nutrition" sub="Log what you eat by meal. Totals update as you go."
        actions={<Button variant="secondary" onClick={exportCsv} disabled={!entries.length}><Download size={16} /> Export CSV</Button>} />

      <div className="mb-4 flex items-center gap-2">
        <Button size="sm" variant="secondary" aria-label="Previous day" onClick={() => setDay(addDays(day, -1))}><ChevronLeft size={16} /></Button>
        <Button size="sm" variant="secondary" aria-label="Next day" onClick={() => setDay(addDays(day, 1))} disabled={day >= today}><ChevronRight size={16} /></Button>
        <p className="font-semibold">{day === today ? "Today" : fmtDay(day)}</p>
        {diary.loading && <span className="text-sm text-steel">Loading…</span>}
      </div>
      {diary.error && <p role="alert" className="mb-4 rounded-[4px] border border-danger/30 bg-danger/5 px-3 py-2 text-sm text-danger">{diary.error} <button className="link" onClick={diary.reload}>Retry</button></p>}

      <div className="grid gap-6 lg:grid-cols-[1fr_320px]">
        <div className="space-y-4">
          {SLOTS.map((slot) => {
            const items = entries.filter((m) => m.slot === slot);
            const kcal = items.reduce((a, m) => a + scaleFood(m.food, m.qty).kcal, 0);
            return (
              <section key={slot} className="panel" aria-labelledby={`slot-${slot}`}>
                <header className="flex items-center justify-between gap-3 border-b border-line px-4 py-2.5">
                  <h2 id={`slot-${slot}`} className="text-lg">{slot}</h2>
                  <span className="num text-lg">{Math.round(kcal)} <span className="font-sans text-sm font-normal text-steel">kcal</span></span>
                </header>
                {items.length > 0 && (
                  <ul className="divide-y divide-line">
                    {items.map((m) => {
                      const f = m.food; const s = scaleFood(f, m.qty);
                      return (
                        <li key={m.id} className="flex items-center gap-3 px-4 py-2.5">
                          <FoodThumb food={f} size={36} />
                          <div className="min-w-0 flex-1">
                            <p className="truncate font-medium">{f.name}</p>
                            <p className="text-sm text-steel tabular-nums">
                              <span className="text-danger">P {round(s.protein)}</span>{"  "}
                              <span className="text-[#7a5600]">C {round(s.carbs)}</span>{"  "}
                              <span className="text-fat">F {round(s.fat)}</span>
                            </p>
                          </div>
                          <label className="sr-only" htmlFor={`q-${m.id}`}>Quantity for {f.name}</label>
                          <div className="flex items-center gap-1">
                            <input id={`q-${m.id}`} inputMode="decimal" className="input h-8 w-16 text-right" value={m.qty}
                              onChange={(e) => setEntries((l) => l.map((x) => x.id === m.id ? { ...x, qty: +e.target.value || 0 } : x))}
                              onBlur={() => saveQty(m)} />
                            <span className="w-5 text-sm text-steel">{f.unit}</span>
                          </div>
                          <span className="num w-12 text-right">{Math.round(s.kcal)}</span>
                          <button aria-label={`Remove ${f.name}`} className="rounded p-1 text-steel hover:text-danger" onClick={() => remove(m)}><Trash2 size={16} /></button>
                        </li>
                      );
                    })}
                  </ul>
                )}
                <div className="flex flex-wrap gap-2 px-4 py-2.5">
                  <Button size="sm" variant="ghost" onClick={() => open(slot)}><Plus size={14} /> Add food</Button>
                  {items.length === 0 && <Button size="sm" variant="ghost" onClick={() => copyYesterday(slot)}><Copy size={14} /> Copy from yesterday</Button>}
                </div>
              </section>
            );
          })}
        </div>

        <aside className="space-y-4 lg:sticky lg:top-20 lg:self-start">
          <div className="panel p-4">
            <p className="text-sm text-steel">Calories</p>
            <p><span className="num text-[2.5rem] leading-none">{Math.round(t.kcal)}</span><span className="ml-1 text-steel">/ {goals.kcal}</span></p>
            <div className="mt-2"><Meter value={t.kcal} max={goals.kcal || 1} color="var(--iron)" label="Calories against goal" /></div>
            <ul className="mt-4 space-y-3">
              {macros.map((m) => (
                <li key={m.key}>
                  <div className="flex justify-between text-sm"><span className="font-semibold">{m.label}</span><span className="tabular-nums text-steel">{Math.round(m.value)} / {m.goal} g</span></div>
                  <div className="mt-1"><Meter value={m.value} max={m.goal || 1} color={m.color} label={`${m.label} against goal`} /></div>
                </li>
              ))}
            </ul>
          </div>
          <p className="text-sm text-steel">Targets come from your goal and are adjusted by your coach.</p>
        </aside>
      </div>

      <Modal open={!!adding} onClose={closeAdd} title={picked ? picked.name : `Add to ${adding?.toLowerCase()}`} wide>
        {adding && (picked
          ? <FoodDetail food={picked} qty={qty} setQty={setQty} onBack={() => setPicked(null)} onAdd={add} slot={adding} />
          : <FoodSearch onPick={choose} onBarcode={() => setBarcodeOpen(true)} onCustom={() => setCustomOpen(true)} />)}
      </Modal>

      <BarcodeModal open={barcodeOpen} onClose={() => setBarcodeOpen(false)} onFound={(f) => { setBarcodeOpen(false); choose(f); }} />
      <CustomFoodModal open={customOpen} onClose={() => setCustomOpen(false)} onSaved={(f) => { setCustomOpen(false); flash("Custom food saved."); choose(f); }} />

      {toast && <div role="status" className="fixed bottom-6 left-1/2 z-50 -translate-x-1/2 rounded-[4px] bg-iron px-4 py-2.5 text-sm text-chalk">{toast}</div>}
    </div>
  );
}

/** Product photo from Open Food Facts, or a neutral placeholder. */
function FoodThumb({ food, size }: { food: Food; size: number }) {
  const [broken, setBroken] = useState(false);
  const src = food.thumbUrl ?? food.imageUrl;
  return (
    <span className="flex shrink-0 items-center justify-center overflow-hidden rounded-[4px] border border-line bg-chalk" style={{ width: size, height: size }}>
      {src && !broken
        ? <img src={src} alt="" loading="lazy" referrerPolicy="no-referrer" className="h-full w-full object-contain" onError={() => setBroken(true)} />
        : <ImageOff size={size / 2.4} className="text-steel/50" aria-hidden />}
    </span>
  );
}

function FoodSearch({ onPick, onBarcode, onCustom }: { onPick: (f: Food) => void; onBarcode: () => void; onCustom: () => void }) {
  const [q, setQ] = useState("");
  const [debounced, setDebounced] = useState("");
  useEffect(() => { const id = setTimeout(() => setDebounced(q.trim()), 350); return () => clearTimeout(id); }, [q]);
  const res = useApi(() => get<Food[]>(`/foods?q=${encodeURIComponent(debounced)}`), [debounced]);
  const results = res.data ?? [];

  return (
    <>
      <div className="flex gap-2">
        <div className="relative flex-1">
          <Search size={18} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-steel" />
          <Input autoFocus aria-label="Search food" placeholder="Search food or brand" className="pl-9" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
        <Button variant="secondary" aria-label="Find by barcode" onClick={onBarcode}><ScanBarcode size={18} /></Button>
      </div>
      <p className="mt-2 text-sm text-steel" aria-live="polite">
        {res.loading ? (debounced.length >= 3 ? "Searching, including Open Food Facts…" : "Searching…") : res.error ?? `${results.length} food${results.length === 1 ? "" : "s"}`}
      </p>
      <ul className="mt-1 max-h-80 divide-y divide-line overflow-y-auto">
        {results.map((f) => (
          <li key={f.id}><button onClick={() => onPick(f)} className="flex w-full items-center gap-3 px-1 py-2 text-left hover:bg-black/[0.03]">
            <FoodThumb food={f} size={40} />
            <span className="min-w-0 flex-1">
              <span className="block truncate font-semibold">{f.name}{f.custom && <span className="ml-2 text-xs font-normal text-steel">Your food</span>}</span>
              <span className="block truncate text-sm text-steel">{f.brand ? `${f.brand}, ` : ""}{f.per} {f.unit}</span>
            </span>
            <span className="num shrink-0">{Math.round(f.kcal)} <span className="font-sans text-sm font-normal text-steel">kcal</span></span>
          </button></li>
        ))}
        {!res.loading && !res.error && results.length === 0 && <li className="py-4 text-steel">No food called “{q}”. Add it yourself and it will be saved for next time.</li>}
      </ul>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
        <button className="link text-sm" onClick={onCustom}>Create a custom food</button>
        <OffCredit />
      </div>
    </>
  );
}

/** Open Food Facts data is ODbL and photos are CC BY-SA: credit is required wherever they are shown. */
function OffCredit() {
  return <p className="text-xs text-steel">Products and photos: <a className="link" href="https://world.openfoodfacts.org" target="_blank" rel="noreferrer">Open Food Facts</a> (ODbL, CC BY-SA)</p>;
}

function FoodDetail({ food, qty, setQty, onBack, onAdd, slot }: { food: Food; qty: number; setQty: (n: number) => void; onBack: () => void; onAdd: () => void; slot: MealSlot }) {
  const s = scaleFood(food, qty);
  const k = qty / food.per;
  const extras = ([["Fibre", food.fiber], ["Sugars", food.sugars], ["Salt", food.salt]] as const).filter(([, v]) => v != null);
  return (
    <div>
      <button onClick={onBack} className="text-sm text-steel hover:text-ink">← Back to search</button>
      <div className="mt-3 flex gap-4">
        {food.imageUrl && <img src={food.imageUrl} alt={food.name} referrerPolicy="no-referrer" className="h-32 w-32 shrink-0 rounded-panel border border-line bg-white object-contain" />}
        <div className="min-w-0">
          <p className="text-sm text-steel">{food.brand ? `${food.brand}. ` : ""}Values per {food.per} {food.unit}: {Math.round(food.kcal)} kcal</p>
          {food.nutriScore && <p className="mt-1 text-sm">Nutri-Score <span className="num rounded bg-iron px-1.5 text-chalk uppercase">{food.nutriScore}</span></p>}
          {food.barcode && <p className="mt-1 text-xs text-steel">Barcode {food.barcode}</p>}
        </div>
      </div>
      <div className="mt-4 flex flex-wrap items-end gap-3">
        <Field label="Quantity">{(id) => <Input id={id} type="number" min={1} value={qty} onChange={(e) => setQty(+e.target.value || 0)} className="w-28" />}</Field>
        <span className="pb-2 text-steel">{food.unit}</span>
        <div className="flex flex-wrap gap-1 pb-1">{[0.5, 1, 1.5, 2].map((m) => <Chip key={m} active={qty === food.per * m} onClick={() => setQty(food.per * m)}>{m}×</Chip>)}</div>
      </div>
      <dl className="mt-5 grid grid-cols-4 gap-px overflow-hidden rounded-panel border border-line bg-line text-center">
        {[["kcal", s.kcal, "var(--iron)"], ["Protein", s.protein, "var(--plate-red)"], ["Carbs", s.carbs, "var(--plate-yellow)"], ["Fat", s.fat, "var(--plate-green)"]].map(([label, v, c]) => (
          <div key={label as string} className="bg-surface px-2 py-3" style={{ boxShadow: `inset 0 3px 0 ${c}` }}>
            <dt className="text-sm text-steel">{label as string}</dt><dd className="num text-2xl">{round(v as number, label === "kcal" ? 0 : 1)}</dd>
          </div>
        ))}
      </dl>
      {extras.length > 0 && <p className="mt-2 text-sm text-steel">{extras.map(([label, v]) => `${label} ${round((v as number) * k, 1)} g`).join(" · ")}</p>}
      <div className="mt-5 flex items-center justify-between gap-3">
        {food.source === "off" ? <OffCredit /> : <span />}
        <Button onClick={onAdd} disabled={qty <= 0}>Add to {slot.toLowerCase()}</Button>
      </div>
    </div>
  );
}

function BarcodeModal({ open, onClose, onFound }: { open: boolean; onClose: () => void; onFound: (f: Food) => void }) {
  const [code, setCode] = useState("");
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  async function lookUp(e: FormEvent) {
    e.preventDefault();
    const c = code.replace(/\s/g, "");
    if (!/^\d{8,14}$/.test(c)) { setError("A barcode has 8 to 14 digits."); return; }
    setBusy(true); setError(undefined);
    try { onFound(await get<Food>(`/foods/barcode/${c}`)); setCode(""); }
    catch (err) { setError(err instanceof ApiError && err.status === 404 ? "No product with this barcode in Open Food Facts yet. Create it as a custom food." : errorMessage(err)); }
    finally { setBusy(false); }
  }
  return (
    <Modal open={open} onClose={onClose} title="Find by barcode">
      <form onSubmit={lookUp} className="space-y-3">
        <Field label="Barcode (EAN / UPC)" error={error} hint="The digits under the bars on the packet. Camera scanning comes later.">
          {(id, d) => <Input id={id} inputMode="numeric" autoFocus aria-describedby={d} aria-invalid={!!error} value={code} onChange={(e) => setCode(e.target.value)} placeholder="3017624010701" />}
        </Field>
        <div className="flex justify-end gap-2"><Button type="button" variant="ghost" onClick={onClose}>Cancel</Button><Button type="submit" disabled={busy}>{busy ? "Looking up…" : "Look up"}</Button></div>
      </form>
    </Modal>
  );
}

function CustomFoodModal({ open, onClose, onSaved }: { open: boolean; onClose: () => void; onSaved: (f: Food) => void }) {
  const empty = { name: "", per: 100, unit: "g", kcal: "", protein: "", carbs: "", fat: "" };
  const [f, setF] = useState(empty);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const nums: [keyof typeof f, string][] = [["kcal", "Calories"], ["protein", "Protein (g)"], ["carbs", "Carbs (g)"], ["fat", "Fat (g)"]];
  async function save(e: FormEvent) {
    e.preventDefault();
    try {
      const food = await post<Food>("/foods", { name: f.name, per: +f.per, unit: f.unit, kcal: +f.kcal, protein: +f.protein, carbs: +f.carbs, fat: +f.fat });
      setF(empty); setErrors({}); onSaved(food);
    } catch (err) {
      setErrors(err instanceof ApiError && Object.keys(err.fieldErrors).length ? err.fieldErrors : { name: errorMessage(err) });
    }
  }
  return (
    <Modal open={open} onClose={onClose} title="Custom food">
      <form className="space-y-3" onSubmit={save}>
        <Field label="Name" error={errors.name}>{(id) => <Input id={id} required placeholder="Homemade harira" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />}</Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Portion" error={errors.per}>{(id) => <Input id={id} type="number" min={1} value={f.per} onChange={(e) => setF({ ...f, per: +e.target.value })} />}</Field>
          <Field label="Unit">{(id) => <Select id={id} value={f.unit} onChange={(e) => setF({ ...f, unit: e.target.value })}><option>g</option><option>ml</option></Select>}</Field>
        </div>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {nums.map(([k, label]) => <Field key={k} label={label} error={errors[k]}>{(id) => <Input id={id} type="number" min={0} step="any" required value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })} />}</Field>)}
        </div>
        <div className="flex justify-end gap-2 pt-2"><Button type="button" variant="ghost" onClick={onClose}>Cancel</Button><Button type="submit">Save food</Button></div>
      </form>
    </Modal>
  );
}
