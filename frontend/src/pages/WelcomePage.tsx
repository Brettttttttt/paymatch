import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { api, type Session } from "../api";
import { Problem } from "../components/Feedback";
import { FitBars } from "../components/FitBars";
import { useAction } from "../useAction";

export function WelcomePage() {
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  useEffect(() => {
    document.title = "PayMatch";
  }, []);

  function enter(session: Session) {
    // Nothing from an earlier login may stay. The session itself is replaced, because the page is watching it.
    queries.removeQueries({ predicate: (query) => query.queryKey.length > 1 || query.queryKey[0] !== "session" });
    queries.setQueryData(["session"], session);
    navigate(session.demo ? "/review" : "/overview", { replace: true });
  }
  const demo = useAction(api.startDemo, enter);
  const login = useAction(() => api.login(email, password), enter);

  return (
    <main className="welcome">
      <div className="welcome-intro">
        <p className="brand">PayMatch</p>
        <div>
          <h1>Find out which invoice each payment was for</h1>
          <p className="lead">
            PayMatch compares your invoices with your bank statement. It suggests matches and says why. You decide.
          </p>
        </div>
        <figure>
          <FitBars
            paymentMinor={70_000}
            allocations={[
              {
                invoiceId: "example",
                invoiceNumber: "INV-002",
                customerName: "Bina Jaya",
                owedMinor: 120_000,
                amountMinor: 70_000,
              },
            ]}
          />
          <figcaption>A payment that covers part of an invoice. The striped part is still owed.</figcaption>
        </figure>
      </div>
      <div className="welcome-enter">
        <section>
          <h2>Try it with sample data</h2>
          <p>You get a private demo that is deleted after 24 hours. No sign-up needed.</p>
          <button type="button" className="large" disabled={demo.isPending} onClick={() => demo.mutate(undefined)}>
            {demo.isPending ? "Preparing your demo…" : "Try the demo"}
          </button>
          <Problem error={demo.error} />
        </section>
        <form
          onSubmit={(event) => {
            event.preventDefault();
            login.mutate(undefined);
          }}
        >
          <h2>Log in</h2>
          <label>
            Email
            <input
              type="email"
              autoComplete="username"
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </label>
          <label>
            Password
            <input
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
          </label>
          <button type="submit" className="second" disabled={login.isPending}>
            Log in
          </button>
          <Problem error={login.error} />
        </form>
      </div>
    </main>
  );
}
