// FIT-033 user dashboard: calories, next workout, week, coach message.
// Data: nutrition-service (diary, goals), training-service (workouts), coaching-service (messages).
import clsx from "clsx";
import { Check, Play } from "lucide-react";
import { Link } from "react-router-dom";
import { Barbell } from "../../components/Barbell";
import { Avatar, Button, Panel } from "../../components/ui";
import { get } from "../../lib/api";
import { useAuth } from "../../lib/auth";
import { useExercises } from "../../lib/exercises";
import { addDays, fmtDay, scaleFood, toDay, weekOf, weekday } from "../../lib/format";
import type { Conversation, DiaryEntry, NutritionGoals, Workout } from "../../lib/types";
import { useApi } from "../../lib/useApi";

const greeting = () => { const h = new Date().getHours(); return h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening"; };

export function Dashboard() {
  const TODAY = toDay(new Date());
  const week = weekOf(TODAY);
  const { session } = useAuth();
  const { byId: exerciseById } = useExercises();
  const diary = useApi(() => get<DiaryEntry[]>(`/diary?date=${TODAY}`), [TODAY]);
  const goalsReq = useApi(() => get<NutritionGoals>("/nutrition/goals"), []);
  const plan = useApi(() => get<Workout[]>(`/workouts?from=${week[0]}&to=${addDays(TODAY, 30)}`), [TODAY]);
  const convs = useApi(() => get<Conversation[]>("/messages/conversations"), []);
  const goals = goalsReq.data ?? { kcal: 0, protein: 0, carbs: 0, fat: 0 };
  const t = (diary.data ?? []).reduce((a, m) => { const s = scaleFood(m.food, m.qty); return { kcal: a.kcal + s.kcal, protein: a.protein + s.protein, carbs: a.carbs + s.carbs, fat: a.fat + s.fat }; }, { kcal: 0, protein: 0, carbs: 0, fat: 0 });
  const workouts = plan.data ?? [];
  const next = workouts.find((w) => w.status === "planned" && w.date >= TODAY);
  const weekWorkouts = workouts.filter((w) => w.date <= week[6]);
  const doneThisWeek = weekWorkouts.filter((w) => w.status === "done").length;
  const coach = convs.data?.find((c) => c.active);
  const macros = [
    { key: "protein", label: "Protein", value: t.protein, goal: goals.protein, color: "var(--plate-red)" },
    { key: "carbs", label: "Carbs", value: t.carbs, goal: goals.carbs, color: "var(--plate-yellow)" },
    { key: "fat", label: "Fat", value: t.fat, goal: goals.fat, color: "var(--plate-green)" },
  ];

  return (
    <div className="space-y-6">
      <div>
        <p className="text-steel">{fmtDay(TODAY)}</p>
        <h1 className="mt-0.5">{greeting()}, {session?.name.split(" ")[0]}</h1>
      </div>

      {/* Hero: today's intake as a loaded bar */}
      <section className="panel overflow-hidden" aria-labelledby="load-h">
        <div className="flex flex-wrap items-end justify-between gap-4 px-5 pt-5">
          <div>
            <h2 id="load-h" className="text-lg">Today's load</h2>
            <p className="mt-1">
              <span className="num text-[3.5rem] leading-none">{Math.round(t.kcal)}</span>
              <span className="ml-2 text-steel">of {goals.kcal} kcal</span>
            </p>
            <p className="text-sm text-steel">{Math.max(0, goals.kcal - Math.round(t.kcal))} kcal left today</p>
          </div>
          <Link to="/app/nutrition"><Button variant="secondary">Log food</Button></Link>
        </div>
        <div className="px-2 pt-2 sm:px-6"><Barbell loads={macros} /></div>
        <dl className="grid grid-cols-3 border-t border-line">
          {macros.map((m) => (
            <div key={m.key} className="border-r border-line px-3 py-3 last:border-r-0 sm:px-5">
              <dt className="flex items-center gap-2 text-sm text-steel"><span className="h-3 w-1.5 rounded-sm" style={{ background: m.color }} />{m.label}</dt>
              <dd className="mt-0.5 whitespace-nowrap"><span className="num text-2xl">{Math.round(m.value)}</span><span className="text-sm text-steel"> / {m.goal} g</span></dd>
            </div>
          ))}
        </dl>
      </section>

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        {!next ? (
          <Panel title="Next workout">
            <p className="text-steel">Nothing planned yet.</p>
            <Link to="/app/workouts/new" className="mt-3 inline-block"><Button><Play size={16} /> Plan a workout</Button></Link>
          </Panel>
        ) : (
        <Panel title="Next workout" action={next.assignedBy && <span className="text-sm text-steel">From {next.assignedBy}</span>}>
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <p className="font-display text-3xl font-bold">{next.name}</p>
              <p className="text-steel">{next.date === TODAY ? "Today" : fmtDay(next.date)} · {next.exercises.length} exercises</p>
            </div>
            <Link to={`/app/workouts/${next.id}/session`}><Button><Play size={16} /> Start workout</Button></Link>
          </div>
          <ol className="mt-4 divide-y divide-line border-t border-line">
            {next.exercises.map((we, i) => {
              const ex = exerciseById(we.exerciseId);
              const top = we.sets[we.sets.length - 1];
              if (!top) return null;
              return (
                <li key={i} className="flex items-center justify-between gap-3 py-2.5">
                  <span className="flex items-center gap-3"><span className="num w-5 text-steel">{i + 1}</span>{ex?.name ?? we.exerciseId}</span>
                  <span className="text-sm text-steel tabular-nums">{we.sets.length} × {top.reps}{top.weight ? ` @ ${top.weight} kg` : " s"}</span>
                </li>
              );
            })}
          </ol>
        </Panel>
        )}

        <div className="space-y-6">
          <Panel title="This week">
            <ol className="grid grid-cols-7 gap-1 text-center">
              {week.map((d) => {
                const w = weekWorkouts.find((x) => x.date === d);
                const isToday = d === TODAY;
                return (
                  <li key={d} className="flex flex-col items-center gap-1.5">
                    <span className={clsx("text-xs", isToday ? "font-semibold text-ink" : "text-steel")}>{weekday(d)}</span>
                    <span
                      title={w ? `${w.name} (${w.status})` : "Rest day"}
                      className={clsx(
                        "flex h-9 w-9 items-center justify-center rounded-full border text-xs font-semibold",
                        w?.status === "done" && "border-fat bg-fat text-white",
                        w?.status === "planned" && "border-brand text-brand",
                        w?.status === "skipped" && "border-dashed border-steel text-steel",
                        !w && "border-transparent bg-black/[0.04]",
                        isToday && "ring-2 ring-iron ring-offset-2",
                      )}
                    >
                      {w?.status === "done" ? <Check size={16} /> : w ? w.name.slice(0, 1).toUpperCase() : ""}
                    </span>
                  </li>
                );
              })}
            </ol>
            <p className="mt-3 text-sm text-steel">{weekWorkouts.length ? `${doneThisWeek} of ${weekWorkouts.length} sessions done this week.` : "No sessions planned this week."}</p>
          </Panel>

          <Panel title="Weight" action={<Link to="/app/progress" className="link text-sm">See progress</Link>}>
            <p className="text-sm text-steel">Weight tracking is not connected to the server yet.</p>
          </Panel>
        </div>
      </div>

      {coach ? (
        <Panel title="From your coach" action={<Link to="/app/messages" className="link text-sm">{coach.lastMessage ? "Reply" : "Write"}</Link>}>
          <div className="flex gap-3">
            <Avatar name={coach.partnerName} />
            <div>
              <p className="font-semibold">{coach.partnerName}{coach.unread > 0 && <span className="ml-2 text-sm font-normal text-protein">{coach.unread} new</span>}</p>
              <p className="mt-0.5 max-w-prose">{coach.lastMessage ?? "No messages yet. Say hello to your coach."}</p>
            </div>
          </div>
        </Panel>
      ) : (
        <Panel title="Coaching"><p className="text-steel">No coach yet. <Link to="/app/coaches" className="link">Find a coach</Link></p></Panel>
      )}
    </div>
  );
}
