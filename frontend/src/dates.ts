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

const time = new Intl.DateTimeFormat("en-GB", { hour: "numeric", minute: "2-digit" });
const longDay = new Intl.DateTimeFormat("en-GB", { weekday: "long", day: "numeric", month: "long", year: "numeric" });

export const formatTime = (instant: string) => time.format(new Date(instant));
export const formatDayOf = (instant: string) => longDay.format(new Date(instant));
