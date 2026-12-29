import { useMutation, useQueryClient } from "@tanstack/react-query";

/** Sends a change to the server, then reloads everything on screen so that no old amount stays visible. */
export function useAction<Input, Output>(
  action: (input: Input) => Promise<Output>,
  onDone?: (output: Output, input: Input) => void,
) {
  const queries = useQueryClient();
  return useMutation({
    mutationFn: action,
    onSuccess: onDone,
    onSettled: () => queries.invalidateQueries({ predicate: (query) => query.queryKey[0] !== "session" }),
  });
}
