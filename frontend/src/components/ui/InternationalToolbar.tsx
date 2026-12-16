import { Coins, Globe, Moon, Sun } from 'lucide-react';
import { useOptionalPreferences } from '../../context/PreferencesContext';
import { DISPLAY_CURRENCIES, SUPPORTED_LANGUAGES, type AppLanguage, type DisplayCurrency } from '../../lib/i18n';

export function InternationalToolbar({ compact = false }: { compact?: boolean }) {
  const prefs = useOptionalPreferences();
  if (!prefs) return null;

  return (
    <div className="flex flex-wrap items-center gap-1.5">
      <label className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs text-slate-700">
        <Globe className="h-3.5 w-3.5 text-indigo-600" />
        <select
          aria-label="Interface language"
          value={prefs.language}
          onChange={(e) => prefs.setLanguage(e.target.value as AppLanguage)}
          className="bg-transparent font-medium focus:outline-none"
        >
          {SUPPORTED_LANGUAGES.map((l) => (
            <option key={l.code} value={l.code}>
              {compact ? l.code.toUpperCase() : l.nativeLabel}
            </option>
          ))}
        </select>
      </label>

      <label className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs text-slate-700">
        <Coins className="h-3.5 w-3.5 text-emerald-600" />
        <select
          aria-label="Display currency"
          value={prefs.displayCurrency}
          onChange={(e) => prefs.setDisplayCurrency(e.target.value as DisplayCurrency)}
          className="bg-transparent font-medium focus:outline-none"
        >
          {DISPLAY_CURRENCIES.map((c) => (
            <option key={c.code} value={c.code}>
              {c.code === 'ORIGINAL' ? (compact ? 'Native' : c.label) : c.code}
            </option>
          ))}
        </select>
      </label>

      <button
        type="button"
        onClick={prefs.toggleTheme}
        aria-label={prefs.theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
        title={prefs.theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
        className="inline-flex items-center justify-center rounded-lg border border-slate-200 bg-white p-1.5 text-slate-600 hover:bg-slate-100"
      >
        {prefs.theme === 'dark' ? <Sun className="h-3.5 w-3.5 text-amber-500" /> : <Moon className="h-3.5 w-3.5" />}
      </button>
    </div>
  );
}
