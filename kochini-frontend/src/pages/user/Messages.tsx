// FIT-092 coach–client chat. Data: coaching-service /api/messages (polled every few seconds).
// An athlete can write to their coach and a coach to their clients once a coaching request is accepted.
import clsx from "clsx";
import { ArrowLeft, Send } from "lucide-react";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { Avatar, Button, Empty } from "../../components/ui";
import { get, post } from "../../lib/api";
import { errorMessage } from "../../lib/auth";
import type { ChatMessage, Conversation } from "../../lib/types";
import { useApi } from "../../lib/useApi";

const POLL_MS = 5000;
const when = (iso?: string | null) => {
  if (!iso) return "";
  const d = new Date(iso);
  return d.toDateString() === new Date().toDateString()
    ? d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
    : d.toLocaleDateString([], { day: "numeric", month: "short" });
};

export function Messages({ coachView }: { coachView?: boolean }) {
  const convs = useApi(() => get<Conversation[]>("/messages/conversations"), []);
  const list = convs.data ?? [];
  const [active, setActive] = useState<string | null>(null);

  // Athletes usually have one coach: open that conversation directly.
  useEffect(() => {
    if (!active && !coachView && list.length > 0) setActive(list[0].partnerId);
  }, [list, active, coachView]);

  // Refresh the list (unread counts) in the background.
  useEffect(() => {
    const t = setInterval(() => get<Conversation[]>("/messages/conversations").then(convs.setData, () => {}), POLL_MS * 3);
    return () => clearInterval(t);
  }, [convs.setData]);

  const current = list.find((c) => c.partnerId === active);

  if (convs.loading && !convs.data) return <p className="text-steel">Loading…</p>;
  if (convs.error) return <p role="alert" className="text-danger">{convs.error} <button className="link" onClick={convs.reload}>Retry</button></p>;
  if (list.length === 0) {
    return coachView
      ? <Empty title="No conversations yet" body="Once you accept a coaching request you can message that client here." action={<Link to="/coach/requests" className="link">See requests</Link>} />
      : <Empty title="No coach yet" body="Messages open once a coach accepts your request." action={<Link to="/app/coaches" className="link">Find a coach</Link>} />;
  }

  return (
    <div className="grid gap-4 lg:grid-cols-[300px_1fr]">
      <nav aria-label="Conversations" className={clsx("panel h-fit", active && "hidden lg:block")}>
        <h1 className="border-b border-line px-4 py-3 text-2xl">Messages</h1>
        <ul className="divide-y divide-line">
          {list.map((c) => (
            <li key={c.partnerId}><button onClick={() => setActive(c.partnerId)} aria-current={active === c.partnerId}
              className={clsx("flex w-full items-center gap-3 px-4 py-3 text-left", active === c.partnerId ? "bg-chalk" : "hover:bg-black/[0.02]")}>
              <Avatar name={c.partnerName} size={32} />
              <span className="min-w-0 flex-1">
                <span className="flex justify-between gap-2"><span className="truncate font-semibold">{c.partnerName}</span><span className="text-xs text-steel">{when(c.lastAt)}</span></span>
                <span className="block truncate text-sm text-steel">{c.lastMessage ?? (c.active ? "Say hello" : "Coaching ended")}</span>
              </span>
              {c.unread > 0 && active !== c.partnerId && <span className="num flex h-5 min-w-5 items-center justify-center rounded-full bg-protein px-1.5 text-xs text-white">{c.unread}</span>}
            </button></li>
          ))}
        </ul>
      </nav>
      {current
        ? <Thread key={current.partnerId} conv={current} coachView={!!coachView} onBack={() => setActive(null)}
            onRead={() => convs.setData((l) => l?.map((c) => (c.partnerId === current.partnerId ? { ...c, unread: 0 } : c)))}
            onSent={(m) => convs.setData((l) => l?.map((c) => (c.partnerId === current.partnerId ? { ...c, lastMessage: m.body, lastAt: m.createdAt } : c)))} />
        : <div className="hidden lg:flex panel items-center justify-center text-steel">Choose a conversation.</div>}
    </div>
  );
}

function Thread({ conv, coachView, onBack, onRead, onSent }: {
  conv: Conversation; coachView: boolean; onBack: () => void; onRead: () => void; onSent: (m: ChatMessage) => void;
}) {
  const [msgs, setMsgs] = useState<ChatMessage[] | null>(null);
  const [text, setText] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const end = useRef<HTMLDivElement>(null);
  const count = msgs?.length ?? 0;

  useEffect(() => {
    let live = true;
    const load = () => get<ChatMessage[]>(`/messages/${conv.partnerId}`).then((m) => {
      if (!live) return;
      setMsgs((prev) => (prev && prev.length === m.length && prev.at(-1)?.id === m.at(-1)?.id ? prev : m));
      if (m.some((x) => !x.mine && !x.readAt)) post(`/messages/${conv.partnerId}/read`).then(onRead, () => {});
    }, (e) => live && setError(errorMessage(e)));
    load();
    const t = setInterval(load, POLL_MS);
    return () => { live = false; clearInterval(t); };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conv.partnerId]);

  // Braces matter: newer browsers make scrollIntoView return a Promise, and an effect may only return a cleanup function.
  useEffect(() => { end.current?.scrollIntoView({ block: "end" }); }, [count]);

  async function send(e: FormEvent) {
    e.preventDefault();
    const body = text.trim();
    if (!body) return;
    setBusy(true); setError(null);
    try {
      const m = await post<ChatMessage>(`/messages/${conv.partnerId}`, { body });
      setMsgs((l) => [...(l ?? []), m]);
      setText("");
      onSent(m);
    } catch (err) { setError(errorMessage(err)); } finally { setBusy(false); }
  }

  return (
    <section className="panel flex h-[calc(100vh-180px)] min-h-[420px] flex-col" aria-label={`Conversation with ${conv.partnerName}`}>
      <header className="flex items-center gap-3 border-b border-line px-4 py-3">
        <button className="lg:hidden rounded p-1" onClick={onBack} aria-label="Back to conversations"><ArrowLeft size={18} /></button>
        <Avatar name={conv.partnerName} />
        <div className="flex-1">
          <p className="font-semibold">{conv.partnerName}</p>
          <p className="text-sm text-steel">{!conv.active ? "Coaching ended, read only" : coachView ? "Your client" : "Your coach"}</p>
        </div>
      </header>
      <div className="flex-1 space-y-4 overflow-y-auto px-4 py-4" aria-live="polite">
        {msgs === null && <p className="text-steel">Loading…</p>}
        {msgs?.length === 0 && <p className="text-center text-sm text-steel">No messages yet. Start the conversation.</p>}
        {msgs?.map((m) => (
          <div key={m.id} className={clsx("flex", m.mine ? "justify-end" : "justify-start")}>
            <div className="max-w-[78%]">
              <p className={clsx("whitespace-pre-wrap break-words rounded-panel px-3 py-2", m.mine ? "bg-iron text-chalk" : "bg-chalk")}>{m.body}</p>
              <p className={clsx("mt-0.5 text-xs text-steel", m.mine && "text-right")}>{when(m.createdAt)}{m.mine && m.readAt ? " · Seen" : ""}</p>
            </div>
          </div>
        ))}
        <div ref={end} />
      </div>
      {error && <p role="alert" className="border-t border-line px-4 py-2 text-sm text-danger">{error}</p>}
      <form onSubmit={send} className="flex items-center gap-2 border-t border-line p-3">
        <label htmlFor="msg" className="sr-only">Message</label>
        <input id="msg" className="input flex-1" maxLength={2000} disabled={!conv.active} placeholder={conv.active ? `Message ${conv.partnerName.split(" ")[0]}` : "Coaching ended"} value={text} onChange={(e) => setText(e.target.value)} />
        <Button type="submit" aria-label="Send" disabled={!text.trim() || busy || !conv.active}><Send size={16} /></Button>
      </form>
    </section>
  );
}
