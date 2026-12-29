import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { api, type HistoryEvent } from "../api";
import { ConfirmButton } from "../components/ConfirmButton";
import { Empty, Pager, Problem } from "../components/Feedback";
import { formatDayOf, formatTime } from "../dates";
import { useAction } from "../useAction";
import { describe } from "../words";

const marks: Record<string, string> = {
  MATCH_CONFIRMED: "money",
  MONEY_EXPLAINED: "explained",
};

export function HistoryPage() {
  const [page, setPage] = useState(0);
  const history = useQuery({ queryKey: ["history", page], queryFn: () => api.history(page) });
  const reverse = useAction(async (event: HistoryEvent) => {
    if (event.action === "MATCH_CONFIRMED") await api.reverseMatch(event.entityId);
    else await api.reverseExplanation(event.entityId);
  });

  const days = Map.groupBy(history.data?.items ?? [], (event) => formatDayOf(event.occurredAt));

  return (
    <>
      <h1>History</h1>
      <p className="intro">Every import and decision, newest first. Reversing one adds a new line and never erases the old one.</p>
      <Problem error={history.error ?? reverse.error} />
      {history.data?.items.length === 0 && page === 0 && (
        <Empty title="Nothing has happened yet">
          <p>Imports and decisions will appear here.</p>
        </Empty>
      )}
      {[...days].map(([day, events]) => (
        <section key={day}>
          <h2>{day}</h2>
          <ul className="rows history">
            {events.map((event) => {
              const { title, text } = describe(event);
              return (
                <li key={event.id}>
                  <time dateTime={event.occurredAt}>{formatTime(event.occurredAt)}</time>
                  <i className={`swatch ${marks[event.action] ?? "blank"}`} aria-hidden="true" />
                  <div>
                    <strong>{title}</strong>
                    <span>
                      {text}
                      {event.actorEmail && `, by ${event.actorEmail}`}
                    </span>
                  </div>
                  {event.reversible && (
                    <ConfirmButton
                      label="Reverse"
                      question="Reverse this decision?"
                      confirmLabel="Reverse it"
                      busy={reverse.isPending}
                      onConfirm={() => reverse.mutate(event)}
                    />
                  )}
                </li>
              );
            })}
          </ul>
        </section>
      ))}
      <Pager page={page} hasMore={history.data?.hasMore ?? false} onChange={setPage} />
    </>
  );
}
