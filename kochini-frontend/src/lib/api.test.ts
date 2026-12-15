// API client: token refresh, retry, logout on a dead session, error mapping.
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

type Call = { url: string; init: RequestInit };
const json = (status: number, body?: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
const user = { id: "u1", name: "Sara", email: "sara@example.com", role: "user" as const, plan: "free" as const, status: "active", onboarded: true };
const tokens = (access: string, refresh: string, expiresIn = 900) => ({ accessToken: access, refreshToken: refresh, expiresIn, user });

let calls: Call[];
let api: typeof import("./api");

beforeEach(async () => {
  vi.resetModules();
  vi.stubGlobal("window", { __ENV__: { API_URL: "http://gw.test/api" } });
  calls = [];
  api = await import("./api");
});
afterEach(() => vi.unstubAllGlobals());

function respond(...responses: Response[]) {
  vi.stubGlobal("fetch", vi.fn(async (url: string, init: RequestInit) => {
    calls.push({ url, init });
    const r = responses.shift();
    if (!r) throw new Error(`unexpected call ${url}`);
    return r;
  }));
}
const auth = (c: Call) => (c.init.headers as Record<string, string>).Authorization;

describe("api", () => {
  it("sends the access token", async () => {
    api.authStore.fromTokens(tokens("a1", "r1"));
    respond(json(200, { ok: true }));
    await expect(api.get("/users/me")).resolves.toEqual({ ok: true });
    expect(calls[0].url).toBe("http://gw.test/api/users/me");
    expect(auth(calls[0])).toBe("Bearer a1");
  });

  it("refreshes once on 401 and retries with the new token", async () => {
    api.authStore.fromTokens(tokens("old", "r1"));
    respond(json(401), json(200, tokens("new", "r2")), json(200, [1]));
    await expect(api.get("/foods")).resolves.toEqual([1]);
    expect(calls[1].url).toBe("http://gw.test/api/auth/refresh");
    expect(JSON.parse(calls[1].init.body as string)).toEqual({ refreshToken: "r1" });
    expect(auth(calls[2])).toBe("Bearer new");
    expect(api.authStore.get()?.refreshToken).toBe("r2");
  });

  it("refreshes ahead of time when the token is about to expire", async () => {
    api.authStore.fromTokens(tokens("old", "r1", 10));
    respond(json(200, tokens("new", "r2")), json(200, {}));
    await api.get("/diary?date=2026-11-04");
    expect(calls.map((c) => c.url)).toEqual(["http://gw.test/api/auth/refresh", "http://gw.test/api/diary?date=2026-11-04"]);
    expect(auth(calls[1])).toBe("Bearer new");
  });

  it("ends the session when the refresh token is rejected", async () => {
    api.authStore.fromTokens(tokens("old", "r1"));
    const seen: unknown[] = [];
    api.authStore.subscribe((s) => seen.push(s));
    respond(json(401), json(401, { detail: "Your session has ended." }));
    await expect(api.get("/foods")).rejects.toMatchObject({ status: 401 });
    expect(api.authStore.get()).toBeNull();
    expect(seen.at(-1)).toBeNull();
  });

  it("maps problem details, including field errors", async () => {
    respond(json(400, { title: "Validation failed", detail: "Some fields are not valid.", errors: { password: "Add at least one number." } }));
    const err = (await api.post("/auth/register", { name: "x" }, false).catch((e: unknown) => e)) as InstanceType<typeof api.ApiError>;
    expect(err).toBeInstanceOf(api.ApiError);
    expect(err.status).toBe(400);
    expect(err.fieldErrors).toEqual({ password: "Add at least one number." });
    expect(auth(calls[0])).toBeUndefined();
  });

  it("reports an unreachable server clearly", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => { throw new TypeError("Failed to fetch"); }));
    await expect(api.get("/coaches")).rejects.toMatchObject({ status: 0, message: expect.stringContaining("Can't reach the server") });
  });

  it("returns nothing for 204", async () => {
    api.authStore.fromTokens(tokens("a1", "r1"));
    respond(new Response(null, { status: 204 }));
    await expect(api.del("/diary/1")).resolves.toBeUndefined();
  });
});
