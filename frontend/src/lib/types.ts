export type Lang = "en" | "hi" | "mr";
export type TxnType = "EXPENSE" | "INCOME" | "TRANSFER";
export type AccountType = "BANK" | "UPI" | "CASH" | "CREDIT_CARD";
export type Frequency = "WEEKLY" | "MONTHLY" | "QUARTERLY" | "YEARLY";

export interface User { id: number; name: string; email: string; role: "USER" | "ADMIN"; language: Lang; emailReminders: boolean; hasPassword: boolean }
export interface Session { accessToken: string; user: User }
export interface AuthConfig { demo: boolean; googleClientId: string | null; email: boolean }
export interface Account { id: number; type: AccountType; name: string; openingBalance: number; balance: number; transactions: number }
export interface Category { id: number; userId: number | null; name: string; type: "EXPENSE" | "INCOME"; icon: string; color: string }
export interface Transaction {
  id: number; accountId: number; toAccountId: number | null; categoryId: number | null; amount: number; type: TxnType;
  merchant: string | null; note: string | null; tags: string | null; txnDate: string; source: string;
  categorySource: "AI" | "USER" | null; receiptFile: string | null;
}
export interface TransactionPage { items: Transaction[]; total: number; moneyIn: number; moneyOut: number; page: number; size: number }
export interface TransactionInput {
  type: TxnType; amount: number; txnDate: string; accountId: number; toAccountId?: number | null; categoryId?: number | null;
  suggestedCategoryId?: number | null; merchant?: string | null; note?: string | null; tags?: string | null; receiptFile?: string | null;
}
export interface Suggestion { categoryId?: number | null; confidence?: number; source?: string }
export interface Budget { id: number; categoryId: number; category: string; limit: number; spent: number; percent: number }
export interface BudgetSuggestion { categoryId: number; category: string; amount: number }
export interface Goal { id: number; name: string; icon: string; target: number; saved: number; targetDate: string; percent: number; monthlyNeeded: number; late: boolean }
export interface WhatIf { averageSpend: number; extraPerMonth: number; monthsNow: number; monthsNew: number; dateNow: string | null; dateNew: string | null }
export interface Bill { id: number; accountId: number | null; categoryId: number | null; merchant: string; amount: number; frequency: Frequency; nextDue: string; detected: boolean; active: boolean }
export interface BillList { perMonth: number; items: Bill[] }
export interface SafeToSpend { income: number; spent: number; spentToday: number; bills: number; goals: number; leftover: number; perDay: number; today: number; daysLeft: number; limitedByBalance: boolean }
export interface HealthPart { name: string; weight: number; score: number; explanation: string; advice: string }
export interface Health { score: number | null; label: string; parts: HealthPart[] }
export interface ForecastRow { categoryId: number; category: string; amount: number; low: number; high: number; lastMonth: number; method: string }
export interface Forecast { month: string; monthName: string; total: number; monthsOfData: number; modelUsed: boolean; rows: ForecastRow[] }
export interface Insight { tone: "good" | "warn" | "info"; title: string; text: string; link: string }
export interface MonthlyInsights { month: string; monthName: string; summary: string | null; insights: Insight[] }
export interface Anomaly { id: number; kind: "UNUSUAL" | "DUPLICATE"; reason: string; transaction: Transaction }
export interface CategoryShare { categoryId: number | null; category: string; amount: number; entries: number; percent: number }
export interface Summary {
  month: string; monthName: string; income: number; expense: number; net: number; previousIncome: number; previousExpense: number;
  categories: CategoryShare[]; days: { date: string; spent: number }[]; uncategorized: number;
}
export interface MonthRow { month: string; income: number; expense: number }
export interface Notice { id: number; type: string; message: string; link: string | null; readAt: string | null; createdAt: string }
export interface Answer { text: string; rows: { label: string; amount: number; detail: string | null }[]; ideas: string[]; link: string | null }
export interface PreviewRow { date: string; type: "INCOME" | "EXPENSE"; amount: number; merchant: string; note: string; categoryId: number | null; alreadyAdded: boolean }
export interface Reading { receiptFile: string; amount: number | null; date: string | null; merchant: string | null; categoryId: number | null }
export interface SplitOverview {
  friends: { person: string; net: number }[];
  splits: { id: number; title: string; amount: number; paidBy: string | null; date: string; shares: { id: number; person: string; amount: number; direction: string; settledAt: string | null }[] }[];
}
export interface Debt { id: number; name: string; balance: number; annualRate: number; monthlyPayment: number }
export interface Plan { months: number; interest: number; order: { name: string; month: number }[] }
export interface Plans { now: Plan; avalanche: Plan; snowball: Plan }
interface F1 { rows: number; keyword_rules: number; tfidf_logreg: number; combined: number }
export interface AdminOverview {
  users: number; transactions: number; corrections: number; mlOnline: boolean;
  activity: { id: number; userId: number | null; action: string; createdAt: string }[];
  model: null | {
    categorizer: { version: string; trained_at: string; rows: number; corrections_used: number };
    forecaster: { version: string; mae_model: number; mae_baseline: number; use_model: boolean };
    evaluation: null | {
      categorization: { known_merchants: F1; unseen_merchants: F1 };
      forecasting: { average_3_month: { mae: number; mape: number }; xgboost: { mae: number; mape: number } };
      anomalies: Record<"z_score" | "isolation_forest" | "used_in_app", { precision: number; recall: number }>;
    };
  };
}
