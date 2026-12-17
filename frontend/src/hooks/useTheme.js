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

  // থিম বদল: সম্ভব হলে বাটনের জায়গা থেকে নতুন থিম গোল হয়ে ছড়িয়ে পড়ে (View Transitions),
  // না হলে সব রঙের transition (theme-anim class) দিয়ে নরম cross-fade হয়।
  const toggleTheme = useCallback((event) => {
    const root = document.documentElement;
    const nextTheme = theme === "light" ? "dark" : "light";
    // DOM class সঙ্গে সঙ্গে বদলাই — snapshot নেওয়ার আগেই নতুন থিম ধরা পড়ে।
    // React state পরে render হয় (class টগল idempotent, তাই কিছু বদলায় না)।
    const apply = () => {
      root.classList.toggle("dark", nextTheme === "dark");
      try { localStorage.setItem(KEY, nextTheme); } catch { /* ignore */ }
      setTheme(nextTheme);
    };

    const reduceMotion = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    const canViewTransition =
      typeof document.startViewTransition === "function" &&
      !reduceMotion &&
      document.visibilityState === "visible";

    if (canViewTransition) {
      root.classList.remove("theme-anim");
      window.clearTimeout(timer.current);

      // বাটনের মাঝবিন্দু — এখান থেকেই নতুন থিম ছড়াবে
      const rect = event?.currentTarget?.getBoundingClientRect?.();
      const x = rect ? rect.left + rect.width / 2 : window.innerWidth / 2;
      const y = rect ? rect.top + rect.height / 2 : window.innerHeight / 2;
      const radius = Math.hypot(
        Math.max(x, window.innerWidth - x),
        Math.max(y, window.innerHeight - y),
      );

      const transition = document.startViewTransition(() => apply());
      transition.ready
        .then(() => {
          root.animate(
            { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${radius}px at ${x}px ${y}px)`] },
            {
              duration: 650,
              easing: "cubic-bezier(0.65, 0, 0.35, 1)",
              fill: "both",
              pseudoElement: "::view-transition-new(root)",
            },
          );
        })
        .catch(() => { /* transition skipped — theme already applied */ });
      return;
    }

    // Fallback: সব রঙের property একসাথে নরমভাবে cross-fade
    root.classList.add("theme-anim");
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => root.classList.remove("theme-anim"), 560);
    apply();
  }, [theme]);

  useEffect(() => () => window.clearTimeout(timer.current), []);

  return { theme, toggleTheme };
}
