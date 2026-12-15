// FIT-077 coaching requests and client assignment. Data: coaching-service /api/coaching-requests/incoming
import { useState } from "react";
import { Avatar, Badge, Button, Empty, PageHeader } from "../../components/ui";
import { get, post } from "../../lib/api";
import { errorMessage } from "../../lib/auth";
import type { CoachingRequest } from "../../lib/types";
import { useApi } from "../../lib/useApi";

const since = (iso: string) => {
  const h = Math.round((Date.now() - new Date(iso).getTime()) / 3_600_000);
  return h < 1 ? "just now" : h < 24 ? `${h} hour${h === 1 ? "" : "s"} ago` : `${Math.round(h / 24)} day${h < 48 ? "" : "s"} ago`;
};

export function Requests() {
  const inbox = useApi(() => get<CoachingRequest[]>("/coaching-requests/incoming?status=pending"), []);
  const [answered, setAnswered] = useState<Record<string, CoachingRequest["status"]>>({});
  const [error, setError] = useState<string | null>(null);
  const list = inbox.data ?? [];

  async function answer(r: CoachingRequest, action: "accept" | "decline") {
    setError(null);
    try {
      const res = await post<CoachingRequest>(`/coaching-requests/${r.id}/${action}`);
      setAnswered((a) => ({ ...a, [r.id]: res.status }));
    } catch (e) { setError(errorMessage(e)); }
  }

  return (
    <div className="max-w-3xl">
      <PageHeader title="Requests" sub="People who asked you to coach them. Accepting adds them to your clients and shares the data they agreed to." />
      {(error || inbox.error) && <p role="alert" className="mb-4 text-sm text-danger">{error ?? inbox.error}</p>}
      {!inbox.loading && list.length === 0 ? <Empty title="No requests" body="New coaching requests show up here." /> : (
        <ul className="space-y-3">
          {list.map((r) => (
            <li key={r.id} className="panel p-4">
              <div className="flex flex-wrap items-start gap-4">
                <Avatar name={r.athleteName} size={44} />
                <div className="min-w-0 flex-1">
                  <p className="font-display text-xl font-semibold">{r.athleteName}</p>
                  <p className="text-sm text-steel">Sent {since(r.createdAt)}. {r.shareData ? "Will share workouts and weight." : "Does not share data yet."}</p>
                  <p className="mt-2 border-l-2 border-line pl-3 text-sm italic text-steel">“{r.message}”</p>
                </div>
                {answered[r.id] ? <Badge tone={answered[r.id] === "accepted" ? "green" : "neutral"}>{answered[r.id] === "accepted" ? "Accepted" : "Declined"}</Badge> : (
                  <div className="flex gap-2"><Button variant="ghost" onClick={() => answer(r, "decline")}>Decline</Button><Button onClick={() => answer(r, "accept")}>Accept</Button></div>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
      {list.length > 0 && list.every((r) => answered[r.id]) && <p className="mt-4 text-sm text-steel">All requests handled.</p>}
    </div>
  );
}
