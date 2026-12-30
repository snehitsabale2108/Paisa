import { describe, expect, it } from "vitest";
import { money, shiftMonth } from "./format";
import { parseQuick } from "./quickAdd";

const today = new Date(2026, 11, 30); // a Wednesday
const read = (s: string) => parseQuick(s, today);

describe("quick add", () => {
  it("reads amount, place and day", () => {
    expect(read("250 swiggy yesterday")).toEqual({ amount: 250, type: "EXPENSE", merchant: "Swiggy", date: "2026-12-29" });
    expect(read("paid 1,250.50 to DMart")).toEqual({ amount: 1250.5, type: "EXPENSE", merchant: "DMart", date: "2026-12-30" });
    expect(read("₹99 netflix on 12 dec")).toMatchObject({ amount: 99, merchant: "Netflix", date: "2026-12-12" });
  });
  it("understands short amounts", () => {
    expect(read("rent 14.5k")?.amount).toBe(14500);
    expect(read("Rs 80 chai")?.amount).toBe(80);
    expect(read("1,20,000 car")?.amount).toBe(120000);
  });
  it("knows income", () => {
    expect(read("salary 50000 on 1 dec")).toMatchObject({ type: "INCOME", merchant: "Salary", date: "2026-12-01" });
    expect(read("+500 from Rohan")).toMatchObject({ type: "INCOME", merchant: "Rohan" });
    expect(read("received 2000 from Sneha")).toMatchObject({ type: "INCOME", merchant: "Sneha" });
  });
  it("puts dates in the past", () => {
    expect(read("400 petrol 5/11")?.date).toBe("2026-11-05");
    expect(read("400 petrol 31 dec")?.date).toBe("2025-12-31");
    expect(read("60 bus last monday")?.date).toBe("2026-12-28");
    expect(read("60 bus 3 days ago")?.date).toBe("2026-12-27");
  });
  it("waits for an amount and leaves names with digits alone", () => {
    expect(read("swiggy")).toBeNull();
    expect(read("0 swiggy")).toBeNull();
    expect(read("340 Tata 1mg")).toMatchObject({ amount: 340, merchant: "Tata 1mg" });
    expect(read("Tata 1mg 340")).toMatchObject({ amount: 340, merchant: "Tata 1mg" });
  });
});

describe("format", () => {
  it("writes rupees the Indian way", () => {
    expect(money(123456)).toBe("₹1,23,456");
    expect(money(99.5)).toBe("₹99.50");
    expect(money(-1500)).toBe("-₹1,500");
  });
  it("moves between months", () => {
    expect(shiftMonth("2026-01", -1)).toBe("2025-12");
    expect(shiftMonth("2026-12", 1)).toBe("2027-01");
  });
});
