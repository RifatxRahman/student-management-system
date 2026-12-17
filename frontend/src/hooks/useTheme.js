import { useCallback, useEffect, useRef, useState } from "react";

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

  // থিম বদলের সময় সব রং নরমভাবে cross-fade হয়
  const toggleTheme = useCallback(() => {
    const root = document.documentElement;
    root.classList.add("theme-anim");
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => root.classList.remove("theme-anim"), 360);
    setTheme((prev) => (prev === "light" ? "dark" : "light"));
  }, []);

  useEffect(() => () => window.clearTimeout(timer.current), []);

  return { theme, toggleTheme };
}
