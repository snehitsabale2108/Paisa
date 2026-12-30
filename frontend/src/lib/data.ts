import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useMemo } from "react";
import { toast } from "@/components/ui/toast";
import { api, ApiError } from "./api";
import { useT } from "./i18n";
import type { Account, Category } from "./types";

export const useGet = <T,>(path: string, enabled = true) => useQuery({ queryKey: [path], queryFn: () => api.get<T>(path), enabled });
export const useAccounts = () => useGet<Account[]>("/api/accounts");

export function useCategories() {
  const q = useGet<Category[]>("/api/categories");
  const byId = useMemo(() => new Map((q.data ?? []).map((c) => [c.id, c])), [q.data]);
  return { ...q, byId, list: q.data ?? [] };
}

/** Runs a change, refreshes every screen that is open, and says what happened. */
export function useAction<V, R = unknown>(run: (v: V) => Promise<R>, opts: { done?: string | ((r: R, v: V) => string | null); after?: (r: R, v: V) => void; quiet?: boolean } = {}) {
  const client = useQueryClient();
  const t = useT();
  return useMutation({
    mutationFn: run,
    onSuccess: (r, v) => {
      void client.invalidateQueries();
      const text = typeof opts.done === "function" ? opts.done(r, v) : opts.done && t(opts.done);
      if (text) toast(text);
      opts.after?.(r, v);
    },
    onError: (e) => { if (!opts.quiet) toast(t(errorText(e)), "bad"); },
  });
}
export const errorText = (e: unknown) => (e instanceof ApiError ? e.message : "Something went wrong. Try again.");
