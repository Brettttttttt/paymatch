import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ChartNoAxesColumn, FileUp, HistoryIcon, Layers, ReceiptText } from "lucide-react";
import { useEffect } from "react";
import { NavLink, Navigate, Route, Routes, useLocation } from "react-router";
import { api, type Session } from "./api";
import { Brand } from "./components/Brand";
import { Empty, Problem } from "./components/Feedback";
import { MoneyStatus } from "./components/MoneyLine";
import { formatMoment } from "./dates";
import { HistoryPage } from "./pages/HistoryPage";
import { ImportPage } from "./pages/ImportPage";
import { InvoicesPage } from "./pages/InvoicesPage";
import { OverviewPage } from "./pages/OverviewPage";
import { ReviewPage } from "./pages/ReviewPage";
import { WelcomePage } from "./pages/WelcomePage";
import { useAction } from "./useAction";

const screens = [
  { path: "/overview", name: "Overview", Icon: ChartNoAxesColumn },
  { path: "/import", name: "Import", Icon: FileUp },
  { path: "/review", name: "Review", Icon: Layers },
  { path: "/invoices", name: "Invoices", Icon: ReceiptText },
  { path: "/history", name: "History", Icon: HistoryIcon },
];

export function App() {
  const session = useQuery({ queryKey: ["session"], queryFn: api.session, staleTime: Infinity });

  if (session.isPending) return <p className="loading">Loading…</p>;
  if (session.isError) {
    return (
      <main className="page">
        <Problem error={session.error} />
        <button type="button" onClick={() => session.refetch()}>
          Try again
        </button>
      </main>
    );
  }
  return session.data ? <SignedIn session={session.data} /> : <WelcomePage />;
}

function SignedIn({ session }: { session: Session }) {
  const queries = useQueryClient();
  const { pathname } = useLocation();
  const totals = useQuery({ queryKey: ["overview"], queryFn: api.overview });
  const logout = useAction(api.logout, () => {
    // Nothing from this login may be left for the next person who uses the browser.
    queries.clear();
    window.location.assign("/");
  });

  useEffect(() => {
    const screen = screens.find(({ path }) => path === pathname);
    document.title = screen ? `${screen.name} – PayMatch` : "PayMatch";
  }, [pathname]);

  return (
    <>
      <a className="skip" href="#main">
        Skip to content
      </a>
      <header className="top">
        <Brand />
        <nav aria-label="Screens">
          {screens.map(({ path, name, Icon }) => (
            <NavLink key={path} to={path}>
              <Icon size={20} aria-hidden="true" />
              {name}
            </NavLink>
          ))}
        </nav>
        <span className="who">
          <span className={session.demo ? "workspace demo" : "workspace"}>{session.workspaceName}</span>
          <button type="button" className="quiet" disabled={logout.isPending} onClick={() => logout.mutate()}>
            {session.demo ? "Leave demo" : "Log out"}
          </button>
        </span>
      </header>
      {session.expiresAt && (
        <aside className="demo-note" aria-label="About this demo">
          This is your own private demo with made-up data. It is deleted on {formatMoment(session.expiresAt)}.
        </aside>
      )}
      {/* The overview shows the same amounts in full. */}
      {pathname !== "/overview" && totals.data && totals.data.receivedMinor > 0 && <MoneyStatus totals={totals.data} />}
      <main className="page" id="main">
        <Problem error={logout.error} />
        <Routes>
          <Route path="/" element={<Navigate to={session.demo ? "/review" : "/overview"} replace />} />
          <Route path="/overview" element={<OverviewPage />} />
          <Route path="/import" element={<ImportPage demo={session.demo} />} />
          <Route path="/review" element={<ReviewPage demo={session.demo} />} />
          <Route path="/invoices" element={<InvoicesPage />} />
          <Route path="/history" element={<HistoryPage />} />
          <Route path="*" element={<Empty title="There is nothing at this address" />} />
        </Routes>
      </main>
    </>
  );
}
