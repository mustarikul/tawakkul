import { AnimatePresence, MotionConfig, motion } from 'framer-motion';
import { BarChart3, Clock, Compass, LayoutGrid, Moon, Settings, Sun } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { ExpressiveFabMenu, M3_SNAPPY, M3_SPRING } from './components/ExpressiveMotion';
import { QiblaView } from './components/QiblaView';
import { SettingsView } from './components/SettingsView';
import { TodayView } from './components/TodayView';
import { TrackerView } from './components/TrackerView';
import { WidgetsView } from './components/WidgetsView';
import { playTakbirPreview, triggerHaptic } from './lib/audio';
import { TRANSLATIONS } from './lib/i18n';
import {
  CITY_PRESETS,
  calculateDailySchedule,
  formatDateKey,
  getCurrentWaqtInfo,
} from './lib/prayerEngine';
import { applyPaletteToRoot, resolveActivePalette } from './lib/themes';
import type { PrayerLog, PrayerStatus, UserSettings, WaqtId } from './lib/types';

type TabId = 'today' | 'tracker' | 'qibla' | 'widgets' | 'settings';

const STORAGE_SETTINGS_KEY = 'tawakkul.settings.v1';
const STORAGE_LOG_KEY = 'tawakkul.prayerlog.v1';

const DEFAULT_SETTINGS: UserSettings = {
  themeMode: 'system',
  colorSource: 'prayer_time',
  customPalette: 'bronze_mosque',
  locationMode: 'manual',
  selectedCity: CITY_PRESETS[0], // Dhaka, Bangladesh
  calculationMethod: 'Karachi',
  madhab: 'hanafi',
  language: 'en',
  fontSize: 'standard',
  reminderEnabled: true,
  reminderMinutesBefore: 15,
  reminderMode: 'sound',
  respectRingerState: true,
  githubRepo: '',
  currentVersion: '1.0.0',
  simulateProhibited: false,
  simulateRinger: 'normal',
};

function loadSettings(): UserSettings {
  try {
    const raw = localStorage.getItem(STORAGE_SETTINGS_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    return { ...DEFAULT_SETTINGS, ...(JSON.parse(raw) as Partial<UserSettings>) };
  } catch {
    return DEFAULT_SETTINGS;
  }
}

function loadPrayerLog(): PrayerLog {
  try {
    const raw = localStorage.getItem(STORAGE_LOG_KEY);
    if (!raw) return {};
    return JSON.parse(raw) as PrayerLog;
  } catch {
    return {};
  }
}

export default function App() {
  const [activeTab, setActiveTab] = useState<TabId>('today');
  const [settings, setSettings] = useState<UserSettings>(loadSettings);
  const [prayerLog, setPrayerLog] = useState<PrayerLog>(loadPrayerLog);
  const [now, setNow] = useState<Date>(() => new Date());
  const [systemDark, setSystemDark] = useState<boolean>(() =>
    typeof window !== 'undefined' && window.matchMedia
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : false
  );
  const [toast, setToast] = useState<string | null>(null);

  // Live 1-second clock tick for hero countdown & prohibited-time detection
  useEffect(() => {
    const timer = window.setInterval(() => setNow(new Date()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  // Listen to OS color scheme changes
  useEffect(() => {
    if (!window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e: MediaQueryListEvent) => setSystemDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  // Persist settings & logs locally
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // Ignore quota errors
    }
  }, [settings]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_LOG_KEY, JSON.stringify(prayerLog));
    } catch {
      // Ignore quota errors
    }
  }, [prayerLog]);

  const schedule = useMemo(
    () =>
      calculateDailySchedule(
        now,
        settings.selectedCity,
        settings.calculationMethod,
        settings.madhab
      ),
    [
      now.getFullYear(),
      now.getMonth(),
      now.getDate(),
      settings.selectedCity,
      settings.calculationMethod,
      settings.madhab,
    ]
  );

  const current = useMemo(
    () => getCurrentWaqtInfo(now, schedule, settings.simulateProhibited),
    [now, schedule, settings.simulateProhibited]
  );

  const isDark =
    settings.themeMode === 'dark' || (settings.themeMode === 'system' && systemDark);

  // Apply Material 3 Expressive tonal palette (with Deep Burgundy override during prohibited times)
  useEffect(() => {
    const palette = resolveActivePalette(
      settings.colorSource,
      settings.customPalette,
      current.phase,
      current.prohibited
    );
    applyPaletteToRoot(palette, isDark);
    document.documentElement.classList.toggle('dark', isDark);
    document.documentElement.lang = settings.language;
    const scale = settings.fontSize === 'small' ? '0.92' : settings.fontSize === 'large' ? '1.1' : '1';
    document.documentElement.style.setProperty('--font-scale', scale);
  }, [
    settings.colorSource,
    settings.customPalette,
    settings.language,
    settings.fontSize,
    current.phase,
    current.prohibited,
    isDark,
  ]);

  const t = TRANSLATIONS[settings.language];

  const showToast = useCallback((message: string) => {
    setToast(message);
    window.setTimeout(() => {
      setToast((prev) => (prev === message ? null : prev));
    }, 3200);
  }, []);

  const handleUpdateSettings = useCallback((patch: Partial<UserSettings>) => {
    triggerHaptic(10);
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const handleSetStatus = useCallback(
    (dateKey: string, waqt: WaqtId, status: PrayerStatus) => {
      triggerHaptic(status === 'in_time' ? [12, 20, 12] : 14);
      setPrayerLog((prev) => ({
        ...prev,
        [dateKey]: {
          ...(prev[dateKey] || {}),
          [waqt]: status,
        },
      }));
      showToast(`${t.waqts[waqt]} · ${t.statuses[status]}`);
    },
    [showToast, t]
  );

  const handleQuickLogActive = useCallback(() => {
    handleSetStatus(formatDateKey(now), current.activeWaqt, 'in_time');
  }, [handleSetStatus, now, current.activeWaqt]);

  const handleTestReminder = useCallback(() => {
    const res = playTakbirPreview(
      settings.reminderMode,
      settings.respectRingerState,
      settings.simulateRinger
    );
    showToast(res.note);
  }, [settings.reminderMode, settings.respectRingerState, settings.simulateRinger, showToast]);

  const handleToggleTheme = useCallback(() => {
    handleUpdateSettings({ themeMode: isDark ? 'light' : 'dark' });
  }, [handleUpdateSettings, isDark]);

  const navItems: Array<{ id: TabId; label: string; icon: typeof Clock }> = [
    { id: 'today', label: t.nav.today, icon: Clock },
    { id: 'tracker', label: t.nav.tracker, icon: BarChart3 },
    { id: 'qibla', label: t.nav.qibla, icon: Compass },
    { id: 'widgets', label: t.nav.widgets, icon: LayoutGrid },
    { id: 'settings', label: t.nav.settings, icon: Settings },
  ];

  return (
    <MotionConfig reducedMotion="user">
      <div className="min-h-screen m3-canvas">
        {/* Clean 3-Zone Top Bar */}
        <header
          className="sticky top-0 z-30 border-b backdrop-blur-md"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--m3-surface) 88%, transparent)',
            borderColor: 'var(--m3-outline-variant)',
          }}
        >
          <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-8 px-4 sm:px-6 lg:px-8">
            {/* Zone 1: Single-line Brand Wordmark */}
            <button
              type="button"
              onClick={() => setActiveTab('today')}
              className="text-xl font-bold tracking-tight whitespace-nowrap shrink-0 cursor-pointer"
              style={{ color: 'var(--m3-on-surface)' }}
            >
              {t.appName}
            </button>

            {/* Zone 2: 5 concise single-line nav links (desktop) */}
            <nav className="hidden md:flex items-center gap-6" aria-label="Primary navigation">
              {navItems.map((item) => {
                const active = activeTab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      triggerHaptic(8);
                      setActiveTab(item.id);
                    }}
                    className={`relative py-2 text-sm font-medium whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                      active ? 'font-semibold' : 'm3-text-muted hover:opacity-80'
                    }`}
                    style={active ? { color: 'var(--m3-primary)' } : undefined}
                  >
                    {item.label}
                    {active ? (
                      <motion.span
                        layoutId="desktop-nav-underline"
                        transition={M3_SNAPPY}
                        className="absolute left-0 right-0 -bottom-0.5 h-0.5 rounded-full"
                        style={{ backgroundColor: 'var(--m3-primary)' }}
                      />
                    ) : null}
                  </button>
                );
              })}
            </nav>

            {/* Zone 3: 1 primary action (Light/Dark toggle) */}
            <div className="flex items-center shrink-0">
              <button
                type="button"
                onClick={handleToggleTheme}
                aria-label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
                className="flex h-10 w-10 items-center justify-center rounded-full cursor-pointer active:scale-95 transition-transform"
                style={{
                  backgroundColor: 'var(--m3-primary-container)',
                  color: 'var(--m3-on-primary-container)',
                }}
              >
                {isDark ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
              </button>
            </div>
          </div>
        </header>

        {/* Main Content Viewport */}
        <main className="mx-auto max-w-6xl px-4 pt-6 pb-24 sm:px-6 lg:px-8 md:pb-12">
          <AnimatePresence mode="wait">
            <motion.div
              key={activeTab}
              initial={{ opacity: 0, y: 12 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -8 }}
              transition={M3_SPRING}
            >
              {activeTab === 'today' ? (
                <TodayView
                  now={now}
                  schedule={schedule}
                  current={current}
                  settings={settings}
                  log={prayerLog}
                  t={t}
                  onSetStatus={handleSetStatus}
                  onOpenSettings={() => setActiveTab('settings')}
                  onTestReminder={handleTestReminder}
                />
              ) : null}

              {activeTab === 'tracker' ? (
                <TrackerView
                  now={now}
                  todaySchedule={schedule}
                  log={prayerLog}
                  lang={settings.language}
                  t={t}
                  onSetStatus={handleSetStatus}
                />
              ) : null}

              {activeTab === 'qibla' ? (
                <QiblaView
                  city={settings.selectedCity}
                  lang={settings.language}
                  t={t}
                />
              ) : null}

              {activeTab === 'widgets' ? (
                <WidgetsView
                  schedule={schedule}
                  current={current}
                  settings={settings}
                  log={prayerLog}
                  lang={settings.language}
                  t={t}
                  onSetStatus={handleSetStatus}
                />
              ) : null}

              {activeTab === 'settings' ? (
                <SettingsView
                  settings={settings}
                  t={t}
                  onUpdate={handleUpdateSettings}
                />
              ) : null}
            </motion.div>
          </AnimatePresence>
        </main>

        {/* Mobile Expressive Bottom Navigation Bar (compact height <= 68px) */}
        <nav
          className="fixed bottom-0 left-0 right-0 z-30 border-t backdrop-blur-md md:hidden"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--m3-surface-container-low) 94%, transparent)',
            borderColor: 'var(--m3-outline-variant)',
          }}
          aria-label="Mobile navigation"
        >
          <div className="grid grid-cols-5 h-16 items-center px-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => {
                    triggerHaptic(8);
                    setActiveTab(item.id);
                  }}
                  className="flex flex-col items-center justify-center gap-0.5 min-h-[48px] cursor-pointer"
                  style={{
                    color: active ? 'var(--m3-primary)' : 'var(--m3-on-surface-variant)',
                  }}
                >
                  <div className="relative flex h-7 w-12 items-center justify-center rounded-full">
                    {active ? (
                      <motion.span
                        layoutId="mobile-nav-pill"
                        transition={M3_SNAPPY}
                        className="absolute inset-0 rounded-full"
                        style={{ backgroundColor: 'var(--m3-primary-container)' }}
                      />
                    ) : null}
                    <Icon className="relative z-10 h-4.5 w-4.5" />
                  </div>
                  <span className="text-[11px] font-medium leading-none truncate max-w-full px-0.5">
                    {item.label}
                  </span>
                </button>
              );
            })}
          </div>
        </nav>

        {/* Material 3 Expressive FAB Menu */}
        <ExpressiveFabMenu
          t={t}
          isDark={isDark}
          onQuickLog={handleQuickLogActive}
          onTestReminder={handleTestReminder}
          onToggleTheme={handleToggleTheme}
          onOpenQibla={() => setActiveTab('qibla')}
        />

        {/* Expressive Snackbar Toast */}
        <AnimatePresence>
          {toast ? (
            <motion.div
              initial={{ opacity: 0, y: 20, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 12, scale: 0.96 }}
              transition={M3_SNAPPY}
              role="status"
              className="fixed left-1/2 bottom-20 z-50 -translate-x-1/2 rounded-full px-5 py-2.5 text-sm font-medium shadow-lg max-w-[92vw] truncate md:bottom-8"
              style={{
                backgroundColor: 'var(--m3-on-surface)',
                color: 'var(--m3-surface)',
              }}
            >
              {toast}
            </motion.div>
          ) : null}
        </AnimatePresence>
      </div>
    </MotionConfig>
  );
}
