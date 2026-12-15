import { describe, expect, it } from "vitest";
import { addDays, round, scaleFood, toDay, weekOf } from "./format";
import type { Food } from "./types";

const oats: Food = { id: "f1", name: "Rolled oats", per: 100, unit: "g", kcal: 379, protein: 13, carbs: 68, fat: 6.5 };

describe("format", () => {
  it("scales a food to the eaten quantity", () => {
    expect(scaleFood(oats, 60)).toEqual({ kcal: 227.4, protein: 7.8, carbs: 40.8, fat: 3.9 });
  });

  it("rounds to the given decimals", () => {
    expect(round(3.14159, 2)).toBe(3.14);
    expect(round(2.5)).toBe(3);
  });

  it("handles local days across month and year ends", () => {
    expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
    expect(addDays("2026-03-01", -1)).toBe("2026-02-28");
    expect(toDay(new Date(2026, 10, 4))).toBe("2026-11-04");
  });

  it("weeks start on Monday", () => {
    const w = weekOf("2026-11-04"); // a Wednesday
    expect(w[0]).toBe("2026-11-02");
    expect(w).toHaveLength(7);
    expect(w[6]).toBe("2026-11-08");
  });
});
