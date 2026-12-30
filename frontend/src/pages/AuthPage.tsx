import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { z } from "zod";
import { Coin, Logo, Rosette } from "@/components/Coin";
import { Fields, type FieldDef } from "@/components/FormDialog";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { errorText, useGet } from "@/lib/data";
import { useT } from "@/lib/i18n";
import { email, name, password } from "@/lib/schemas";
import type { AuthConfig, Lang, Session } from "@/lib/types";

type Mode = "login" | "register" | "forgot" | "reset";
const EMAIL: FieldDef = { name: "email", label: "Email", type: "email", autoComplete: "email", placeholder: "you@example.com" };
const NEW: FieldDef = { name: "password", label: "Password", type: "password", autoComplete: "new-password", hint: "8 characters or more" };
const FORMS: Record<Mode, { title: string; text: string; fields: FieldDef[]; schema: z.ZodType<any, any>; save: string }> = {
  login: { title: "Welcome back", text: "Log in to see where your money stands.", fields: [EMAIL, { name: "password", label: "Password", type: "password", autoComplete: "current-password" }], schema: z.object({ email, password: z.string().min(1, "Enter your password.") }), save: "Log in" },
  register: { title: "Create your account", text: "It takes less than a minute.", fields: [{ name: "name", label: "Your name", autoComplete: "name" }, EMAIL, NEW], schema: z.object({ name: name("Enter your name.", 80), email, password }), save: "Create account" },
  forgot: { title: "Forgot your password?", text: "Enter your email and we will send you a link to choose a new one.", fields: [EMAIL], schema: z.object({ email }), save: "Send the link" },
  reset: { title: "Choose a new password", text: "You will be logged out on your other devices.", fields: [NEW], schema: z.object({ password }), save: "Save password" },
};

export function LanguagePicker() {
  const { lang, setLang } = useAuth();
  const all: [Lang, string][] = [["en", "English"], ["hi", "हिन्दी"], ["mr", "मराठी"]];
  return (
    <div className="flex gap-1" role="group" aria-label="Language">
      {all.map(([l, label]) => <button key={l} lang={l} aria-pressed={lang === l} onClick={() => setLang(l)} className={`min-h-9 rounded-lg px-2.5 ${lang === l ? "bg-brand-soft font-semibold text-brand" : "text-muted hover:text-ink"}`}>{label}</button>)}
    </div>
  );
}

export function AuthPage({ mode }: { mode: Mode }) {
  const t = useT();
  const navigate = useNavigate();
  const client = useQueryClient();
  const [params] = useSearchParams();
  const { start } = useAuth();
  const config = useGet<AuthConfig>("/api/auth/config").data;
  const [busy, setBusy] = useState(false);
  const f = FORMS[mode];

  const enter = (s: Session) => { start(s); navigate("/", { replace: true }); };
  const submit = async (v: Record<string, string>) => {
    if (mode === "login" || mode === "register") return enter(await api.post<Session>(`/api/auth/${mode}`, v));
    const r = await api.post<{ message: string }>(`/api/auth/${mode}`, mode === "reset" ? { ...v, token: params.get("token") ?? "" } : v);
    toast(t(r.message));
    if (mode === "reset") navigate("/login");
    void client;
  };
  const demo = async () => {
    setBusy(true);
    try { enter(await api.post<Session>("/api/auth/demo")); } catch (e) { toast(t(errorText(e)), "bad"); } finally { setBusy(false); }
  };

  return (
    <main className="grid min-h-dvh lg:grid-cols-[1.1fr_1fr]">
      <section className="relative flex flex-col justify-between overflow-hidden bg-panel p-6 text-white sm:p-10 lg:min-h-dvh lg:p-14">
        <Rosette className="-right-64 -bottom-72 w-[46rem] text-white/12" />
        <div className="relative flex items-center gap-3"><Logo size={48} /><span className="font-display text-3xl font-bold">Paisa</span></div>
        <div className="relative mt-8 max-w-lg lg:mt-0">
          <h1 className="text-4xl leading-[1.08] sm:text-5xl lg:text-6xl">{t("Know what you can spend today.")}</h1>
          <p className="mt-4 max-w-md text-lg text-white/80">{t("Paisa adds up your money, takes away bills and goals, and gives you one clear number.")}</p>
        </div>
        <ul className="relative mt-8 hidden space-y-3 lg:block">
          {([["utensils", "marigold", 1, "Payments sort themselves into categories"], ["repeat", "leaf", 2, "Bills and subscriptions are found for you"], ["target", "rani", 0, "Goals show how much to save each month"]] as const).map(([icon, color, seed, text]) => (
            <li key={text} className="flex items-center gap-3 text-lg"><Coin icon={icon} color={color} seed={seed} size={42} /> {t(text)}</li>
          ))}
        </ul>
      </section>
      <section className="flex flex-col px-6 py-8 sm:px-10 lg:py-14">
        <div className="self-end"><LanguagePicker /></div>
        <div className="m-auto w-full max-w-sm py-6">
          <h2 className="text-3xl">{t(f.title)}</h2>
          <p className="mt-1 mb-6 text-muted">{t(f.text)}</p>
          <Fields focus key={mode} fields={f.fields} schema={f.schema} values={{ name: "", email: "", password: "" }} save={f.save} onSave={submit} />
          {mode === "login" && <Link to="/forgot" className="mt-4 inline-block font-medium text-brand">{t("Forgot your password?")}</Link>}
          {(mode === "login" || mode === "register") && (config?.demo || config?.googleClientId) && (
            <div className="mt-6 space-y-3 border-t pt-6">
              {config.googleClientId && <GoogleButton clientId={config.googleClientId} onDone={enter} />}
              {config.demo && <><Button variant="accent" className="w-full" busy={busy} onClick={demo}>{t("Look around with a sample account")}</Button><p className="text-center text-[0.95rem] text-muted">{t("Made-up data, no sign-up needed")}</p></>}
            </div>
          )}
          <p className="mt-6 text-center">
            {mode === "register" ? <>{t("Already have an account?")} <Link to="/login" className="font-semibold text-brand">{t("Log in")}</Link></>
              : mode === "login" ? <>{t("New to Paisa?")} <Link to="/register" className="font-semibold text-brand">{t("Create account")}</Link></>
                : <Link to="/login" className="font-semibold text-brand">{t("Back to log in")}</Link>}
          </p>
        </div>
      </section>
    </main>
  );
}

function GoogleButton({ clientId, onDone }: { clientId: string; onDone: (s: Session) => void }) {
  const box = useRef<HTMLDivElement>(null);
  const t = useT();
  useEffect(() => {
    const show = () => {
      const g = (window as any).google?.accounts?.id;
      if (!g || !box.current) return;
      g.initialize({ client_id: clientId, callback: (r: { credential: string }) => api.post<Session>("/api/auth/google", { credential: r.credential }).then(onDone).catch((e) => toast(t(errorText(e)), "bad")) });
      g.renderButton(box.current, { theme: "outline", size: "large", width: 320 });
    };
    if ((window as any).google) return show();
    const s = document.createElement("script");
    s.src = "https://accounts.google.com/gsi/client";
    s.async = true;
    s.onload = show;
    document.head.append(s);
  }, [clientId]); // eslint-disable-line react-hooks/exhaustive-deps
  return <div ref={box} className="flex justify-center" />;
}
