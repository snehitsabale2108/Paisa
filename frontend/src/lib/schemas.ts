import { z } from "zod";

/** Accepts "1,250.50" and gives back the number 1250.5. */
const amount = (min: number, message: string) =>
  z.union([z.string(), z.number()]).transform((v) => (typeof v === "number" ? v : v.trim() === "" ? NaN : Number(v.replace(/[₹,\s]/g, ""))))
    .refine((n) => Number.isFinite(n) && n >= min && n < 1e10 && Math.abs(n * 100 - Math.round(n * 100)) < 1e-6, message);
export const money = amount(0.01, "Enter an amount above zero.");
export const moneyOrZero = amount(0, "This amount is not right.");
export const anyMoney = amount(-1e10, "This amount is not right.");
export const name = (message: string, max = 60) => z.string().trim().min(1, message).max(max, "Use a shorter name.");
export const date = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Choose a date.");
export const optionalId = z.union([z.string(), z.number(), z.null()]).transform((v) => (v ? Number(v) : null));
export const password = z.string().min(8, "Use 8 to 72 characters.").max(72, "Use 8 to 72 characters.");
export const email = z.string().trim().min(1, "Enter your email.").regex(/^[^@\s]+@[^@\s]+\.[^@\s]+$/, "This email does not look right.");
