// FIT-077 request a coach. Data: coaching-service /api/coaches, /api/coaching-requests
import { useState, type FormEvent } from "react";
import { Avatar, Badge, Button, Empty, Field, Modal, PageHeader } from "../../components/ui";
import { get, post } from "../../lib/api";
import { errorMessage } from "../../lib/auth";
import type { Coach, CoachingRequest } from "../../lib/types";
import { useApi } from "../../lib/useApi";

export function FindCoach() {
  const coaches = useApi(() => get<Coach[]>("/coaches"), []);
  const mine = useApi(() => get<CoachingRequest[]>("/coaching-requests/mine"), []);
  const [req, setReq] = useState<string | null>(null);
  const [message, setMessage] = useState("");
  const [share, setShare] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const coach = coaches.data?.find((c) => c.id === req);
  const statusFor = (id: string) => mine.data?.find((r) => r.coachId === id && (r.status === "pending" || r.status === "accepted"))?.status;

  async function send(e: FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      const r = await post<CoachingRequest>("/coaching-requests", { coachId: req, message, shareData: share });
      mine.setData((l) => [r, ...(l ?? [])]);
      setReq(null); setMessage("");
    } catch (err) { setError(errorMessage(err)); }
  }

  return (
    <div className="max-w-3xl">
      <PageHeader title="Find a coach" sub="Send a request with your goal. The coach accepts or suggests someone better suited." />
      {coaches.error && <p role="alert" className="mb-4 text-sm text-danger">{coaches.error}</p>}
      {coaches.data?.length === 0 && <Empty title="No coaches yet" body="Coaches appear here once they set up their profile." />}
      <ul className="space-y-3">
        {(coaches.data ?? []).map((c) => {
          const status = statusFor(c.id);
          return (
            <li key={c.id} className="panel flex flex-wrap items-center gap-4 p-4">
              <Avatar name={c.name} size={48} />
              <div className="min-w-0 flex-1">
                <p className="font-display text-xl font-semibold">{c.name}</p>
                <p className="text-steel">{c.specialty}</p>
                <p className="text-sm text-steel">{c.clients} client{c.clients === 1 ? "" : "s"}{c.rating ? `, rated ${c.rating}` : ""}.{c.slots ? ` Available ${c.slots.toLowerCase()}.` : ""}</p>
              </div>
              {status === "accepted" ? <Badge tone="green">Your coach</Badge>
                : status === "pending" ? <Badge tone="blue">Request sent</Badge>
                : !c.acceptingClients ? <Badge>Not taking clients</Badge>
                : <Button variant="secondary" onClick={() => { setReq(c.id); setError(null); }}>Request coaching</Button>}
            </li>
          );
        })}
      </ul>
      <Modal open={!!req} onClose={() => setReq(null)} title={`Request ${coach?.name.split(" ")[0] ?? ""} as your coach`}>
        <form onSubmit={send} className="space-y-4">
          {error && <p role="alert" className="text-sm text-danger">{error}</p>}
          <Field label="What do you want help with?" hint="Your goal, schedule and any injuries.">{(id, d) => <textarea id={id} aria-describedby={d} rows={4} className="input" required maxLength={1000} value={message} onChange={(e) => setMessage(e.target.value)} />}</Field>
          <label className="flex items-start gap-2 text-sm"><input type="checkbox" checked={share} onChange={(e) => setShare(e.target.checked)} className="mt-0.5 h-4 w-4 accent-[var(--plate-blue)]" /> Share my workouts and weight with this coach if they accept</label>
          <div className="flex justify-end gap-2"><Button type="button" variant="ghost" onClick={() => setReq(null)}>Cancel</Button><Button type="submit">Send request</Button></div>
        </form>
      </Modal>
    </div>
  );
}
