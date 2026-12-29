const calm = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;

/** Gives a short movement time to be seen while the server is already working. */
export const pressTime = () => new Promise<void>((resolve) => setTimeout(resolve, calm() ? 0 : 240));
