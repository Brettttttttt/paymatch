import { useMutation, useQueryClient, type QueryFilters } from "@tanstack/react-query";

/** Sends a change to the server, then reloads everything on screen so that no old amount stays visible. */
export function useAction<Input, Output>(
  action: (input: Input) => Promise<Output>,
  onDone?: (output: Output, input: Input) => void,
) {
  const queries = useQueryClient();
  return useMutation({
    mutationFn: action,
    onSuccess: onDone,
    onSettled: async () => {
      const shown: QueryFilters = { predicate: (query) => query.queryKey[0] !== "session" };
      // A list that is loading for the first time is not asked for again, and could keep an answer from before the change.
      await queries.cancelQueries(shown);
      await queries.invalidateQueries(shown);
    },
  });
}
