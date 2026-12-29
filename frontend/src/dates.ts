const day = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
const moment = new Intl.DateTimeFormat("en-GB", {
  day: "numeric",
  month: "short",
  year: "numeric",
  hour: "numeric",
  minute: "2-digit",
});

/** A date without a time, such as 2027-01-18, is the same day everywhere. */
export const formatDay = (date: string) => day.format(new Date(`${date}T00:00:00Z`));

export const formatMoment = (instant: string) => moment.format(new Date(instant));
