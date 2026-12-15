// FIT-020 login (POST /api/auth/login) / FIT-183 Google sign-in (not built yet)
import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { Button, Field, Input } from "../../components/ui";
import { errorMessage, homeFor, useAuth } from "../../lib/auth";
import { AuthLayout, GoogleButton } from "./AuthLayout";

const DEMO = [
  { label: "Athlete", email: "sara@kochini.app" },
  { label: "Coach", email: "youssef@kochini.app" },
  { label: "Admin", email: "admin@kochini.app" },
];

export function Login() {
  const { login } = useAuth();
  const nav = useNavigate();
  const from = (useLocation().state as { from?: string } | null)?.from;
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (!email || !password) { setError("Enter your email and password."); return; }
    setBusy(true);
    try {
      const s = await login(email, password);
      nav(s.role === "user" && !s.onboarded ? "/onboarding" : from ?? homeFor(s.role), { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthLayout
      title="Log in"
      sub="Welcome back. Pick up where you left off."
      footer={<>New to KOCHINI? <Link to="/register" className="link">Create an account</Link></>}
    >
      <form onSubmit={submit} className="space-y-4" noValidate>
        {error && <p role="alert" className="rounded-[4px] border border-danger/30 bg-danger/5 px-3 py-2 text-sm text-danger">{error}</p>}
        <Field label="Email">{(id) => <Input id={id} type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />}</Field>
        <Field label="Password">{(id) => <Input id={id} type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />}</Field>
        <div className="flex justify-end"><Link to="/forgot-password" className="link text-sm">Forgot password?</Link></div>
        <Button type="submit" className="w-full" disabled={busy}>{busy ? "Logging in…" : "Log in"}</Button>
      </form>
      <div className="my-6 flex items-center gap-3 text-sm text-steel"><span className="h-px flex-1 bg-line" />or<span className="h-px flex-1 bg-line" /></div>
      <GoogleButton label="Continue with Google" onClick={() => setError("Google sign-in is not available yet. Use your email and password.")} />

      <div className="mt-8 rounded-panel border border-dashed border-line p-4">
        <p className="text-sm font-semibold">Demo accounts</p>
        <p className="text-sm text-steel">When the backend runs with the demo profile. The password is the <code>DEMO_PASSWORD</code> set for the stack.</p>
        <div className="mt-3 flex flex-wrap gap-2">
          {DEMO.map((d) => <Button key={d.email} size="sm" variant="secondary" onClick={() => setEmail(d.email)}>{d.label}</Button>)}
        </div>
      </div>
    </AuthLayout>
  );
}
