import type { WebServices } from "@car-rental/web-shared";

const storageKey = "car-rental:customer-return-path";

/** Chỉ khôi phục đường dẫn nội bộ. Callback OIDC là điểm nhận, không phải đích đến. */
function isCallback(pathname: string) {
  try {
    return /^\/auth\/callback\/?$/i.test(decodeURIComponent(pathname));
  } catch {
    return false;
  }
}

function safeReturnPath(value: string | null, origin: string): string | null {
  if (
    value === null ||
    !value.startsWith("/") ||
    value.startsWith("//") ||
    value.includes("\\") ||
    [...value].some((char) => char < " " || char === "\u007f")
  ) {
    return null;
  }

  const url = new URL(value, origin);
  if (
    url.origin !== origin ||
    url.pathname.startsWith("//") ||
    /%2f|%5c/i.test(url.pathname) ||
    isCallback(url.pathname)
  ) {
    return null;
  }
  return url.pathname + url.search + url.hash;
}

function currentPath() {
  return (
    window.location.pathname + window.location.search + window.location.hash
  );
}

function remember(path: string | null) {
  try {
    if (path === null) window.sessionStorage.removeItem(storageKey);
    else window.sessionStorage.setItem(storageKey, path);
  } catch {
    // Nếu trình duyệt chặn storage, lượt đăng nhập vẫn có thể quay về trang tìm xe.
  }
}

/** Đọc một lần sau khi Keycloak đã xử lý callback, rồi xoá đường quay về. */
export function takeReturnPath() {
  try {
    const path = window.sessionStorage.getItem(storageKey);
    window.sessionStorage.removeItem(storageKey);
    return safeReturnPath(path, window.location.origin) ?? "/";
  } catch {
    return "/";
  }
}

/** Giữ vị trí hiện tại qua check-sso và đăng nhập tương tác (BR-120/129, frontend-guideline §6). */
export function withReturnPath(auth: WebServices["auth"]): WebServices["auth"] {
  let initialization: Promise<boolean> | undefined;
  return {
    ...auth,
    initialize() {
      initialization ??= (async () => {
        const isReturning = isCallback(window.location.pathname);
        if (!isReturning)
          remember(safeReturnPath(currentPath(), window.location.origin));
        try {
          return await auth.initialize();
        } finally {
          if (!isReturning) remember(null);
        }
      })();
      return initialization;
    },
    async login() {
      remember(safeReturnPath(currentPath(), window.location.origin));
      try {
        await auth.login();
      } catch (failure) {
        remember(null);
        throw failure;
      }
    },
    logout() {
      remember(null);
      return auth.logout();
    },
  };
}
