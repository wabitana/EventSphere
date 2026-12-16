export function formatCurrency(amount: number | null | undefined, currency = 'ETB'): string {
  if (amount === null || amount === undefined) {
    return 'Free';
  }
  if (amount === 0) {
    return 'Free';
  }
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency,
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `${currency} ${amount.toFixed(2)}`;
  }
}

export function formatEventDate(isoString: string, timezone = 'UTC'): string {
  try {
    return new Intl.DateTimeFormat('en-US', {
      dateStyle: 'medium',
      timeStyle: 'short',
      timeZone: timezone,
    }).format(new Date(isoString));
  } catch {
    return new Date(isoString).toLocaleString();
  }
}

export function formatShortDate(isoString: string, timezone = 'UTC'): string {
  try {
    return new Intl.DateTimeFormat('en-US', {
      month: 'short',
      day: 'numeric',
      year: 'numeric',
      timeZone: timezone,
    }).format(new Date(isoString));
  } catch {
    return new Date(isoString).toLocaleDateString();
  }
}

export function getEventCountdown(startIso: string, endIso: string): { label: string; live: boolean; ended: boolean } {
  const now = Date.now();
  const start = new Date(startIso).getTime();
  const end = new Date(endIso).getTime();
  if (Number.isNaN(start) || Number.isNaN(end)) {
    return { label: '', live: false, ended: false };
  }
  if (now > end) {
    return { label: 'Ended', live: false, ended: true };
  }
  if (now >= start && now <= end) {
    return { label: 'Live Now', live: true, ended: false };
  }
  const diffMins = Math.floor((start - now) / 60000);
  if (diffMins < 60) {
    return { label: `Starts in ${Math.max(1, diffMins)}m`, live: false, ended: false };
  }
  const diffHours = Math.floor(diffMins / 60);
  if (diffHours < 24) {
    return { label: `Starts in ${diffHours}h`, live: false, ended: false };
  }
  const diffDays = Math.floor(diffHours / 24);
  const remHours = diffHours % 24;
  return {
    label: remHours > 0 ? `Starts in ${diffDays}d ${remHours}h` : `Starts in ${diffDays}d`,
    live: false,
    ended: false,
  };
}
