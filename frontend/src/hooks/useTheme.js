import { useCallback, useEffect, useRef, useState } from "react";
import { flushSync } from "react-dom";

const KEY = "sms-theme";

function getInitialTheme() {
  try {
    const saved = localStorage.getItem(KEY);
    if (saved === "light" || saved === "dark") return saved;
  } catch { /* storage unavailable */ }
  return window.matchMedia?.("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

export function useTheme() {
  const [theme, setTheme] = useState(getInitialTheme);

  useEffect(() => {
    document.documentElement.classList.toggle("dark", theme === "dark");
    try { localStorage.setItem(KEY, theme); } catch { /* ignore */ }
  }, [theme]);

  const timer = useRef(null);

  // থিম বদল: সম্ভব হলে পুরো পাতার নরম cross-fade (View Transitions),
  // না হলে সব রঙের transition (theme-anim class) দিয়ে।
  const toggleTheme = useCallback(() => {
    const root = document.documentElement;
    const nextTheme = theme === "light" ? "dark" : "light";
    const apply = () => {
      root.classList.toggle("dark", nextTheme === "dark");
      flushSync(() => setTheme(nextTheme));
      try { localStorage.setItem(KEY, nextTheme); } catch { /* ignore */ }
    };

    const reduceMotion = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    const canViewTransition =
      typeof document.startViewTransition === "function" &&
      !reduceMotion &&
      document.visibilityState === "visible";

    if (canViewTransition) {
      root.classList.remove("theme-anim");
      window.clearTimeout(timer.current);
      document.startViewTransition(() => apply());
      return;
    }

    // Fallback: সব রঙের property একসাথে নরমভাবে cross-fade
    root.classList.add("theme-anim");
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => root.classList.remove("theme-anim"), 480);
    apply();
  }, [theme]);

  useEffect(() => () => window.clearTimeout(timer.current), []);

  return { theme, toggleTheme };
}
