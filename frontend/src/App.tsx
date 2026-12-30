import { lazy, Suspense } from "react";
import { Navigate, Route, Routes } from "react-router";
import { Shell } from "./components/Shell";
import { Button } from "./components/ui/button";
import { Empty, Spinner } from "./components/ui/misc";
import { useAuth } from "./lib/auth";
import { useT } from "./lib/i18n";
import { AuthPage } from "./pages/AuthPage";

const Dashboard = lazy(() => import("./pages/Dashboard"));
const Transactions = lazy(() => import("./pages/Transactions"));
const ImportPage = lazy(() => import("./pages/Import"));
const Accounts = lazy(() => import("./pages/Accounts"));
const Budgets = lazy(() => import("./pages/Budgets"));
const Goals = lazy(() => import("./pages/Goals"));
const Investments = lazy(() => import("./pages/Investments"));
const Bills = lazy(() => import("./pages/Bills"));
const Insights = lazy(() => import("./pages/Insights"));
const Assistant = lazy(() => import("./pages/Assistant"));
const Splits = lazy(() => import("./pages/Splits"));
const Debts = lazy(() => import("./pages/Debts"));
const Reports = lazy(() => import("./pages/Reports"));
const Settings = lazy(() => import("./pages/Settings"));
const Admin = lazy(() => import("./pages/Admin"));

export default function App() {
  const { user, ready, offline, retry } = useAuth();
  const t = useT();
  if (offline) {
    return (
      <main className="grid min-h-dvh place-items-center">
        <Empty title={t("Paisa cannot reach its server")} text={t("Check that the backend is running, then try again.")}><Button onClick={retry}>{t("Try again")}</Button></Empty>
      </main>
    );
  }
  if (!ready) return <main className="grid min-h-dvh place-items-center"><Spinner size={56} /></main>;
  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<AuthPage mode="login" />} />
        <Route path="/register" element={<AuthPage mode="register" />} />
        <Route path="/forgot" element={<AuthPage mode="forgot" />} />
        <Route path="/reset" element={<AuthPage mode="reset" />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    );
  }
  return (
    <Shell>
      <Suspense fallback={<div className="grid h-60 place-items-center"><Spinner /></div>}>
        <Routes>
          <Route index element={<Dashboard />} />
          <Route path="transactions" element={<Transactions />} />
          <Route path="import" element={<ImportPage />} />
          <Route path="accounts" element={<Accounts />} />
          <Route path="budgets" element={<Budgets />} />
          <Route path="goals" element={<Goals />} />
          <Route path="investments" element={<Investments />} />
          <Route path="bills" element={<Bills />} />
          <Route path="insights" element={<Insights />} />
          <Route path="assistant" element={<Assistant />} />
          <Route path="splits" element={<Splits />} />
          <Route path="loans" element={<Debts />} />
          <Route path="reports" element={<Reports />} />
          <Route path="settings" element={<Settings />} />
          {user.role === "ADMIN" && <Route path="admin" element={<Admin />} />}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Suspense>
    </Shell>
  );
}
