import { Component, type ReactNode } from "react";
import { useT } from "@/lib/i18n";
import { Button } from "./ui/button";
import { Empty } from "./ui/misc";

/** Shown instead of a blank page when a screen has a bug. */
export class ErrorScreen extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError = () => ({ failed: true });
  render() { return this.state.failed ? <Message /> : this.props.children; }
}

function Message() {
  const t = useT();
  return (
    <main className="grid min-h-dvh place-items-center">
      <Empty title={t("This screen has a problem")} text={t("Your data is safe. Load the page again to continue.")}><Button onClick={() => location.assign("/")}>{t("Load again")}</Button></Empty>
    </main>
  );
}
