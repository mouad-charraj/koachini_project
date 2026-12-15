// FIT-076 coach workspace: current clients and open requests.
// Data: coaching-service /api/coaching-requests/incoming, /api/messages/conversations.
// Adherence and progress per client need the training/progress data sharing that is not built yet.
import { MessageSquare, Search } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router-dom";
import { Avatar, Badge, Empty, Input, PageHeader, Stat } from "../../components/ui";
import { get } from "../../lib/api";
import type { CoachingRequest, Conversation } from "../../lib/types";
import { useApi } from "../../lib/useApi";

export function CoachDashboard() {
  const clients = useApi(() => get<CoachingRequest[]>("/coaching-requests/incoming?status=accepted"), []);
  const pending = useApi(() => get<CoachingRequest[]>("/coaching-requests/incoming?status=pending"), []);
  const convs = useApi(() => get<Conversation[]>("/messages/conversations"), []);
  const [q, setQ] = useState("");
  const all = clients.data ?? [];
  const list = all.filter((c) => c.athleteName.toLowerCase().includes(q.toLowerCase()));
  const unread = (id: string) => convs.data?.find((c) => c.partnerId === id)?.unread ?? 0;
  const totalUnread = (convs.data ?? []).reduce((n, c) => n + c.unread, 0);

  return (
    <div className="space-y-6">
      <PageHeader title="Clients" sub="The people you coach, and who is waiting for an answer." />
      <div className="panel grid grid-cols-2 gap-6 p-5 md:grid-cols-3">
        <Stat label="Active clients" value={all.length} />
        <Stat label="Open requests" value={pending.data?.length ?? 0} note={<Link to="/coach/requests" className="link">Review</Link>} />
        <Stat label="Unread messages" value={totalUnread} note={<Link to="/coach/messages" className="link">Open messages</Link>} />
      </div>

      {clients.error && <p role="alert" className="text-sm text-danger">{clients.error}</p>}
      {!clients.loading && all.length === 0 ? (
        <Empty title="No clients yet" body="Accept a coaching request and the athlete shows up here." action={<Link to="/coach/requests" className="link">See requests</Link>} />
      ) : (
        <>
          <div className="relative max-w-xs">
            <Search size={18} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-steel" />
            <Input aria-label="Search clients" placeholder="Search clients" className="pl-9" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <ul className="panel divide-y divide-line">
            {list.map((c) => (
              <li key={c.id} className="flex flex-wrap items-center gap-4 px-4 py-3">
                <Avatar name={c.athleteName} size={40} />
                <div className="min-w-0 flex-1">
                  <p className="font-semibold">{c.athleteName}</p>
                  <p className="truncate text-sm text-steel">Since {new Date(c.decidedAt ?? c.createdAt).toLocaleDateString()} · “{c.message}”</p>
                </div>
                {c.shareData ? <Badge tone="green">Shares data</Badge> : <Badge>Private</Badge>}
                <Link to="/coach/messages" className="inline-flex items-center gap-1 text-sm text-brand hover:underline">
                  <MessageSquare size={16} /> Message{unread(c.athleteId) > 0 && <span className="num ml-1 rounded-full bg-protein px-1.5 text-xs text-white">{unread(c.athleteId)}</span>}
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
