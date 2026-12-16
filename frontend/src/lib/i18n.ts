export type AppLanguage = 'en' | 'am' | 'fr' | 'es' | 'ar' | 'de';

export interface LanguageOption {
  code: AppLanguage;
  label: string;
  nativeLabel: string;
  dir: 'ltr' | 'rtl';
}

export const SUPPORTED_LANGUAGES: LanguageOption[] = [
  { code: 'en', label: 'English', nativeLabel: 'English', dir: 'ltr' },
  { code: 'am', label: 'Amharic', nativeLabel: 'አማርኛ', dir: 'ltr' },
  { code: 'fr', label: 'French', nativeLabel: 'Français', dir: 'ltr' },
  { code: 'es', label: 'Spanish', nativeLabel: 'Español', dir: 'ltr' },
  { code: 'ar', label: 'Arabic', nativeLabel: 'العربية', dir: 'rtl' },
  { code: 'de', label: 'German', nativeLabel: 'Deutsch', dir: 'ltr' },
];

export const DISPLAY_CURRENCIES = [
  { code: 'ORIGINAL', label: 'Event Currency' },
  { code: 'ETB', label: 'ETB (Birr)' },
  { code: 'USD', label: 'USD ($)' },
  { code: 'EUR', label: 'EUR (€)' },
  { code: 'GBP', label: 'GBP (£)' },
  { code: 'KES', label: 'KES (KSh)' },
  { code: 'AED', label: 'AED' },
  { code: 'CAD', label: 'CAD (C$)' },
] as const;

export type DisplayCurrency = (typeof DISPLAY_CURRENCIES)[number]['code'];

const USD_PER_UNIT: Record<string, number> = {
  USD: 1,
  ETB: 0.008,
  EUR: 1.08,
  GBP: 1.27,
  KES: 0.0078,
  AED: 0.272,
  CAD: 0.72,
};

export function convertCurrencyAmount(
  amount: number,
  fromCurrency: string,
  toCurrency: DisplayCurrency
): number | null {
  if (toCurrency === 'ORIGINAL' || !fromCurrency || fromCurrency.toUpperCase() === toCurrency) {
    return null;
  }
  const fromRate = USD_PER_UNIT[fromCurrency.toUpperCase()];
  const toRate = USD_PER_UNIT[toCurrency];
  if (!fromRate || !toRate) return null;
  const usdAmount = amount * fromRate;
  return usdAmount / toRate;
}

const TRANSLATIONS: Record<AppLanguage, Record<string, string>> = {
  en: {
    'nav.discover': 'Discover Events',
    'nav.categories': 'Categories',
    'nav.about': 'About',
    'nav.contact': 'Contact',
    'nav.signIn': 'Sign In',
    'nav.getStarted': 'Get Started',
    'hero.title': 'Discover extraordinary events. Enter seamlessly with verified QR tickets.',
    'hero.subtitle': 'EventSphere connects event organizers and attendees worldwide with real-time inventory, local and international payments, hybrid streams, and atomic QR validation.',
    'hero.cta': 'Explore Events',
    'home.featured': 'Featured Events',
    'home.upcoming': 'Upcoming Events',
    'home.categories': 'Browse by Category',
    'event.selectTickets': 'Select Tickets',
    'event.about': 'About this event',
    'event.sponsors': 'Sponsors & Partners',
    'event.polls': 'Live Audience Polls',
    'event.resources': 'Event Materials & Resources',
    'event.networking': 'Attendee Networking Directory',
    'event.comments': 'Comments & Community Discussion',
    'event.joinStream': 'Join Live Virtual Stream',
    'common.quickSearch': 'Quick Search',
    'common.signOut': 'Sign Out',
  },
  am: {
    'nav.discover': 'ዝግጅቶችን ያግኙ',
    'nav.categories': 'ምድቦች',
    'nav.about': 'ስለ እኛ',
    'nav.contact': 'ያግኙን',
    'nav.signIn': 'ግባ',
    'nav.getStarted': 'ይመዝገቡ',
    'hero.title': 'ልዩ ዝግጅቶችን ያግኙ። በተረጋገጡ የQR ቲኬቶች በቀላሉ ይግቡ።',
    'hero.subtitle': 'ኢቬንትስፊር አዘጋጆችንና ታዳሚዎችን በቀጥታ የቲኬት ቁጥጥር፣ በሀገር ውስጥና ዓለም አቀፍ ክፍያ እና በQR ማረጋገጫ ያገናኛል።',
    'hero.cta': 'ዝግጅቶችን ይመልከቱ',
    'home.featured': 'ተመራጭ ዝግጅቶች',
    'home.upcoming': 'የሚመጡ ዝግጅቶች',
    'home.categories': 'በምድብ ይፈልጉ',
    'event.selectTickets': 'ቲኬት ይምረጡ',
    'event.about': 'ስለ ዝግጅቱ',
    'event.sponsors': 'ስፖንሰሮች እና አጋሮች',
    'event.polls': 'የታዳሚዎች የቀጥታ ድምጽ',
    'event.resources': 'የዝግጅቱ ሰነዶች',
    'event.networking': 'የታዳሚዎች መገናኛ',
    'event.comments': 'አስተያየቶች እና ውይይት',
    'event.joinStream': 'የቀጥታ ስርጭትን ይቀላቀሉ',
    'common.quickSearch': 'ፈጣን ፍለጋ',
    'common.signOut': 'ውጣ',
  },
  fr: {
    'nav.discover': 'Découvrir',
    'nav.categories': 'Catégories',
    'nav.about': 'À propos',
    'nav.contact': 'Contact',
    'nav.signIn': 'Connexion',
    'nav.getStarted': 'Commencer',
    'hero.title': 'Découvrez des événements extraordinaires. Accédez avec des billets QR vérifiés.',
    'hero.subtitle': 'EventSphere connecte organisateurs et participants dans le monde entier avec stocks en temps réel, paiements locaux/internationaux et contrôle QR atomique.',
    'hero.cta': 'Explorer',
    'home.featured': 'Événements en vedette',
    'home.upcoming': 'Événements à venir',
    'home.categories': 'Parcourir par catégorie',
    'event.selectTickets': 'Choisir des billets',
    'event.about': 'À propos de cet événement',
    'event.sponsors': 'Sponsors & Partenaires',
    'event.polls': 'Sondages en direct',
    'event.resources': 'Ressources & Documents',
    'event.networking': 'Réseau des participants',
    'event.comments': 'Commentaires et discussion',
    'event.joinStream': 'Rejoindre le direct',
    'common.quickSearch': 'Recherche rapide',
    'common.signOut': 'Déconnexion',
  },
  es: {
    'nav.discover': 'Explorar eventos',
    'nav.categories': 'Categorías',
    'nav.about': 'Acerca de',
    'nav.contact': 'Contacto',
    'nav.signIn': 'Iniciar sesión',
    'nav.getStarted': 'Registrarse',
    'hero.title': 'Descubre eventos extraordinarios. Ingresa sin filas con entradas QR verificadas.',
    'hero.subtitle': 'EventSphere conecta organizadores y asistentes globales con inventario en vivo, pagos internacionales y control de acceso QR.',
    'hero.cta': 'Ver eventos',
    'home.featured': 'Eventos destacados',
    'home.upcoming': 'Próximos eventos',
    'home.categories': 'Explorar por categoría',
    'event.selectTickets': 'Seleccionar entradas',
    'event.about': 'Sobre este evento',
    'event.sponsors': 'Patrocinadores',
    'event.polls': 'Encuestas en vivo',
    'event.resources': 'Materiales del evento',
    'event.networking': 'Networking de asistentes',
    'event.comments': 'Comentarios y debate',
    'event.joinStream': 'Unirse a la transmisión',
    'common.quickSearch': 'Búsqueda rápida',
    'common.signOut': 'Cerrar sesión',
  },
  ar: {
    'nav.discover': 'استكشف الفعاليات',
    'nav.categories': 'الفئات',
    'nav.about': 'من نحن',
    'nav.contact': 'تواصل معنا',
    'nav.signIn': 'تسجيل الدخول',
    'nav.getStarted': 'ابدأ الآن',
    'hero.title': 'اكتشف فعاليات استثنائية. ادخل بسهولة بتذاكر QR موثقة.',
    'hero.subtitle': 'تربط EventSphere المنظمين والحضور عالمياً بمخزون فوري، ومدفوعات محلية ودولية، وبث هجين، والتحقق الآمن من التذاكر.',
    'hero.cta': 'استعراض الفعاليات',
    'home.featured': 'الفعاليات المميزة',
    'home.upcoming': 'الفعاليات القادمة',
    'home.categories': 'تصفح حسب الفئة',
    'event.selectTickets': 'اختر التذاكر',
    'event.about': 'عن هذه الفعالية',
    'event.sponsors': 'الرعاة والشركاء',
    'event.polls': 'استطلاعات الجمهور المباشرة',
    'event.resources': 'ملفات وموارد الفعالية',
    'event.networking': 'دليل التواصل للحضور',
    'event.comments': 'التعليقات والمناقشة',
    'event.joinStream': 'انضم للبث المباشر',
    'common.quickSearch': 'بحث سريع',
    'common.signOut': 'تسجيل الخروج',
  },
  de: {
    'nav.discover': 'Events entdecken',
    'nav.categories': 'Kategorien',
    'nav.about': 'Über uns',
    'nav.contact': 'Kontakt',
    'nav.signIn': 'Anmelden',
    'nav.getStarted': 'Registrieren',
    'hero.title': 'Entdecke besondere Events. Nahtloser Einlass mit verifizierten QR-Tickets.',
    'hero.subtitle': 'EventSphere verbindet Veranstalter und Gäste weltweit mit Echtzeit-Kontingenten, internationalen Zahlungen und sicherem QR-Check-in.',
    'hero.cta': 'Events ansehen',
    'home.featured': 'Empfohlene Events',
    'home.upcoming': 'Kommende Events',
    'home.categories': 'Nach Kategorie suchen',
    'event.selectTickets': 'Tickets wählen',
    'event.about': 'Über dieses Event',
    'event.sponsors': 'Sponsoren & Partner',
    'event.polls': 'Live-Umfragen',
    'event.resources': 'Event-Unterlagen',
    'event.networking': 'Teilnehmer-Networking',
    'event.comments': 'Kommentare & Diskussion',
    'event.joinStream': 'Livestream beitreten',
    'common.quickSearch': 'Schnellsuche',
    'common.signOut': 'Abmelden',
  },
};

export function translateKey(lang: AppLanguage, key: string, fallback?: string): string {
  return TRANSLATIONS[lang]?.[key] ?? TRANSLATIONS.en[key] ?? fallback ?? key;
}

export function getLanguageDir(lang: AppLanguage): 'ltr' | 'rtl' {
  return SUPPORTED_LANGUAGES.find((l) => l.code === lang)?.dir ?? 'ltr';
}
