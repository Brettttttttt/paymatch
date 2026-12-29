import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { api, type Session } from "../api";
import { Brand } from "../components/Brand";
import { Example } from "../components/Example";
import { Problem } from "../components/Feedback";
import { useAction } from "../useAction";

const CODE = "https://github.com/Brettttttttt/paymatch";

export function WelcomePage() {
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  useEffect(() => {
    document.title = "PayMatch: payment matching for small businesses";
  }, []);

  function enter(session: Session) {
    // Nothing from an earlier login may stay. The session itself is replaced, because the page is watching it.
    queries.removeQueries({ predicate: (query) => query.queryKey.length > 1 || query.queryKey[0] !== "session" });
    queries.setQueryData(["session"], session);
    navigate(session.demo ? "/review" : "/overview", { replace: true });
    window.scrollTo(0, 0);
  }
  const demo = useAction(api.startDemo, enter);
  const login = useAction(() => api.login(email, password), enter);

  return (
    <div className="welcome">
      <a className="skip" href="#main">
        Skip to content
      </a>
      <header className="welcome-top">
        <Brand />
        <nav aria-label="PayMatch">
          <a href={CODE}>Code on GitHub</a>
          <a href="#log-in">Log in</a>
        </nav>
      </header>
      <main id="main">
        <section className="hero">
          <div>
            <h1>Payment matching for small businesses</h1>
            <p className="lead">
              PayMatch compares your invoices with your bank statement. It suggests which payment belongs to which
              invoice and says why. You approve, and see the money nobody can explain.
            </p>
            <button type="button" className="large" disabled={demo.isPending} onClick={() => demo.mutate(undefined)}>
              {demo.isPending ? "Preparing your demo…" : "Try the demo"}
            </button>
            <Problem error={demo.error} />
            <p>No sign-up. Your private demo uses made-up data and is deleted after 24 hours.</p>
          </div>
          <Example />
        </section>

        <section className="promise">
          <div>
            <h2>The same bank statement, imported twice</h2>
            <p>
              Statements overlap, and people click twice. PayMatch recognises every row it already has and skips it, so
              your totals stay the same.
            </p>
          </div>
          <table>
            <thead>
              <tr>
                <th scope="col">Bank statement</th>
                <th scope="col">First time</th>
                <th scope="col">Second time</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <th scope="row">Rows added</th>
                <td>7</td>
                <td>0</td>
              </tr>
              <tr>
                <th scope="row">Rows skipped</th>
                <td>0</td>
                <td>7</td>
              </tr>
              <tr className="total">
                <th scope="row">Money received</th>
                <td>RM2,040.00</td>
                <td>RM2,040.00</td>
              </tr>
            </tbody>
          </table>
        </section>

        <section className="promise record">
          <div>
            <h2>A history of every decision</h2>
            <p>
              Reversing a match adds a line and never erases the old one. PayMatch can add up every total again from
              these decisions, to check that the books agree.
            </p>
          </div>
          <ol className="rows history">
            <li>
              <time>10:42</time>
              <i className="swatch money" aria-hidden="true" />
              <div>
                <strong>Match approved</strong>
                <span>TRANSFER: RM320.00 payment, RM300.00 to INV-003</span>
              </div>
            </li>
            <li>
              <time>10:44</time>
              <i className="swatch blank" aria-hidden="true" />
              <div>
                <strong>Match reversed</strong>
                <span>TRANSFER: RM300.00 is owed on INV-003 again</span>
              </div>
            </li>
          </ol>
        </section>

        <section className="enter">
          <div>
            <h2>Java, Spring Boot, and PostgreSQL</h2>
            <p>
              PayMatch is a portfolio project with public code. Every change is tested against a real PostgreSQL
              database, and a release that does not start is replaced by the previous one.
            </p>
            <p>
              <a href={CODE}>Read the code on GitHub</a>
            </p>
          </div>
          <form
            id="log-in"
            className="sheet"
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
                name="email"
                autoComplete="username"
                spellCheck={false}
                required
                value={email}
                onChange={(event) => setEmail(event.target.value)}
              />
            </label>
            <label>
              Password
              <input
                type="password"
                name="password"
                autoComplete="current-password"
                required
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            </label>
            <button type="submit" disabled={login.isPending}>
              {login.isPending ? "Logging in…" : "Log in"}
            </button>
            <Problem error={login.error} />
            <p>Sign-up is closed. Only the demo is open to everyone.</p>
          </form>
        </section>
      </main>
    </div>
  );
}
