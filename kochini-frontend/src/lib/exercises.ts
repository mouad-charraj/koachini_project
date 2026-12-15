// Exercise catalogue from training-service, loaded once per session and shared by every page.
import { useEffect, useState } from "react";
import { get } from "./api";
import type { Exercise } from "./types";

let cache: Promise<Exercise[]> | null = null;
export const loadExercises = () => (cache ??= get<Exercise[]>("/exercises").catch((e) => { cache = null; throw e; }));

export function useExercises() {
  const [list, setList] = useState<Exercise[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { loadExercises().then(setList, (e: Error) => setError(e.message)); }, []);
  const byId = (id: string) => list?.find((e) => e.id === id);
  return { exercises: list ?? [], loading: list === null && !error, error, byId };
}
