import { useEffect, useRef, useState } from "react";

/** Giữ dữ liệu của thao tác trong bộ nhớ và dừng các yêu cầu khi rời màn hình. */
export function useFormAction() {
  const operation = useRef<AbortController | null>(null);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => () => operation.current?.abort(), []);

  async function run(action: (signal: AbortSignal) => Promise<void>) {
    if (operation.current) return;
    const controller = new AbortController();
    operation.current = controller;
    setWorking(true);
    setError(null);
    try {
      await action(controller.signal);
    } catch (failure) {
      if (!controller.signal.aborted) setError(failure);
    } finally {
      operation.current = null;
      if (!controller.signal.aborted) setWorking(false);
    }
  }

  return { run, working, error };
}
