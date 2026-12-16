import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import {
  getLanguageDir,
  translateKey,
  type AppLanguage,
  type DisplayCurrency,
} from '../lib/i18n';

interface PreferencesContextValue {
  language: AppLanguage;
  setLanguage: (lang: AppLanguage) => void;
  displayCurrency: DisplayCurrency;
  setDisplayCurrency: (currency: DisplayCurrency) => void;
  theme: 'light' | 'dark';
  setTheme: (theme: 'light' | 'dark') => void;
  toggleTheme: () => void;
  t: (key: string, fallback?: string) => string;
}

const PreferencesContext = createContext<PreferencesContextValue | undefined>(undefined);

const LANG_KEY = 'eventsphere.pref.language';
const CURRENCY_KEY = 'eventsphere.pref.currency';
const THEME_KEY = 'eventsphere.pref.theme';

export function PreferencesProvider({ children }: { children: ReactNode }) {
  const [language, setLanguageState] = useState<AppLanguage>(() => {
    const saved = localStorage.getItem(LANG_KEY);
    return (saved as AppLanguage) || 'en';
  });

  const [displayCurrency, setDisplayCurrencyState] = useState<DisplayCurrency>(() => {
    const saved = localStorage.getItem(CURRENCY_KEY);
    return (saved as DisplayCurrency) || 'ORIGINAL';
  });

  const [theme, setThemeState] = useState<'light' | 'dark'>(() => {
    const saved = localStorage.getItem(THEME_KEY);
    return saved === 'dark' ? 'dark' : 'light';
  });

  useEffect(() => {
    localStorage.setItem(LANG_KEY, language);
    document.documentElement.lang = language;
    document.documentElement.dir = getLanguageDir(language);
  }, [language]);

  useEffect(() => {
    localStorage.setItem(CURRENCY_KEY, displayCurrency);
  }, [displayCurrency]);

  useEffect(() => {
    localStorage.setItem(THEME_KEY, theme);
    document.documentElement.classList.toggle('dark', theme === 'dark');
  }, [theme]);

  const setLanguage = (lang: AppLanguage) => setLanguageState(lang);
  const setDisplayCurrency = (currency: DisplayCurrency) => setDisplayCurrencyState(currency);
  const setTheme = (t: 'light' | 'dark') => setThemeState(t);
  const toggleTheme = () => setThemeState((prev) => (prev === 'dark' ? 'light' : 'dark'));
  const t = (key: string, fallback?: string) => translateKey(language, key, fallback);

  return (
    <PreferencesContext.Provider
      value={{
        language,
        setLanguage,
        displayCurrency,
        setDisplayCurrency,
        theme,
        setTheme,
        toggleTheme,
        t,
      }}
    >
      {children}
    </PreferencesContext.Provider>
  );
}

export function useOptionalPreferences(): PreferencesContextValue | null {
  return useContext(PreferencesContext) ?? null;
}

export function usePreferences(): PreferencesContextValue {
  const ctx = useContext(PreferencesContext);
  if (!ctx) {
    throw new Error('usePreferences must be used inside PreferencesProvider');
  }
  return ctx;
}
