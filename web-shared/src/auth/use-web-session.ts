import { useEffect, useState } from "react";
import type { WebServices } from "./web-services.js";

type SessionStatus = "checking" | "signedOut" | "signedIn";

/** Chờ Keycloak đọc callback trước khi router đổi URL và bỏ dữ liệu riêng tư khi đăng xuất. */
export function useWebSession(
  auth: WebServices["auth"],
  clearPrivateData: () => void,
) {
  const [status, setStatus] = useState<SessionStatus>("checking");
  const [error, setError] = useState<unknown>(null);
  const [working, setWorking] = useState(false);

  useEffect(() => {
    let active = true;
    void auth.initialize().then(
      (authenticated) => {
        if (active) setStatus(authenticated ? "signedIn" : "signedOut");
      },
      (failure: unknown) => {
        if (!active) return;
        setError(failure);
        setStatus("signedOut");
      },
    );
    return () => {
      active = false;
    };
  }, [auth]);

  async function signIn() {
    if (status === "signedIn") {
      setStatus("signedOut");
      clearPrivateData();
    }
    setWorking(true);
    setError(null);
    try {
      await auth.login();
    } catch (failure) {
      setError(failure);
    } finally {
      setWorking(false);
    }
  }

  async function signOut() {
    setStatus("signedOut");
    setError(null);
    setWorking(true);
    clearPrivateData();
    try {
      await auth.logout();
    } catch (failure) {
      setError(failure);
    } finally {
      setWorking(false);
    }
  }

  return { status, error, working, signIn, signOut };
}
