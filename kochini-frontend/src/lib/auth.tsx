// Session backed by identity-service (FIT-020 / FIT-026).
// The role shown here only drives navigation; every endpoint checks the role in the token itself.
import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { ApiError, authStore, patch, post, type ApiUser, type TokenResponse } from "./api";
import type { Plan, Role } from "./types";

export interface Session { id: string; name: string; email: string; role: Role; plan: Plan; onboarded: boolean }
export type ProfilePatch = Partial<{ name: string; onboarded: boolean; goal: string; level: string; timezone: string }>;

interface AuthCtx {
  session: Session | null;
  login: (email: string, password: string) => Promise<Session>;
  register: (name: string, email: string, password: string) => Promise<Session>;
  logout: () => void;
  saveProfile: (p: ProfilePatch) => Promise<void>;
  /** Local-only change (demo of the Premium upgrade; billing is not built yet). */
  update: (p: Partial<Session>) => void;
}

const toSession = (u: ApiUser): Session => ({ id: u.id, name: u.name, email: u.email, role: u.role, plan: u.plan, onboarded: u.onboarded });

const Ctx = createContext<AuthCtx | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(() => { const s = authStore.get(); return s ? toSession(s.user) : null; });
  const [local, setLocal] = useState<Partial<Session>>({});

  // Logged out elsewhere (refresh failed, other tab): drop the session.
  useEffect(() => authStore.subscribe((s) => setSession(s ? toSession(s.user) : null)), []);

  const value = useMemo<AuthCtx>(() => {
    const start = (t: TokenResponse) => { authStore.fromTokens(t); return toSession(t.user); };
    return {
      session: session ? { ...session, ...local } : null,
      login: async (email, password) => start(await post<TokenResponse>("/auth/login", { email, password }, false)),
      register: async (name, email, password) => start(await post<TokenResponse>("/auth/register", { name, email, password }, false)),
      logout: () => {
        const s = authStore.get();
        authStore.clear();
        setLocal({});
        if (s) post("/auth/logout", { refreshToken: s.refreshToken }, false).catch(() => { /* already gone */ });
      },
      saveProfile: async (p) => { authStore.setUser(await patch<ApiUser>("/users/me", p)); },
      update: (p) => setLocal((l) => ({ ...l, ...p })),
    };
  }, [session, local]);
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useAuth() {
  const c = useContext(Ctx);
  if (!c) throw new Error("useAuth must be used inside AuthProvider");
  return c;
}

export const errorMessage = (e: unknown) => (e instanceof ApiError || e instanceof Error ? e.message : "Something went wrong. Try again.");

export const homeFor = (role: Role) => (role === "coach" ? "/coach" : role === "admin" ? "/admin" : "/app");
