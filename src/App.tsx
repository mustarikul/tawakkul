import { AnimatePresence, MotionConfig, motion } from 'framer-motion';
import { BarChart3, BellRing, Clock, Compass, Settings, Wifi } from 'lucide-react';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { M3_FAST_SPRING, M3_SPATIAL_SPRING } from './components/ExpressiveShapes';
import { PhoneQibla } from './components/PhoneQibla';
import { PhoneSettings } from './components/PhoneSettings';
import { PhoneToday } from './components/PhoneToday';
import { PhoneTracker } from './components/PhoneTracker';
import { WidgetShowcase } from './components/WidgetShowcase';
import { haptics, playNotificationPreview } from './lib/audio';
import {
  clearAccessToken,
  getAccessToken,
  googleSignIn,
  initAuth,
  logout,
} from './lib/googleAuth';
import {
  DriveApiError,
  buildUnifiedBackupPayload,
  countLogRecords,
  deleteDriveBackup,
  downloadDriveBackup,
  getDriveBackupMeta,
  parseUnifiedBackupPayload,
  uploadDriveBackup,
  type DriveBackupMeta,
} from './lib/googleDriveBackup';
import { TRANSLATIONS } from './lib/i18n';
import {
  CITY_PRESETS,
  calculateDailySchedule,
  formatDateKey,
  formatNumber,
  formatTime,
  getCurrentWaqtInfo,
  getSceneDate,
  getWaqtLabel,
  isWaqtStarted,
} from './lib/prayerEngine';
import { applyPaletteToRoot, resolveActivePalette } from './lib/themes';
import type {
  PrayerLog,
  PrayerStatus,
  ScenePreviewId,
  UserSettings,
  WaqtId,
} from './lib/types';

type PhoneTab = 'today' | 'tracker' | 'qibla' | 'settings';

const SETTINGS_KEY = 'tawakkul.settings.v3';
const LOG_KEY = 'tawakkul.log.v3';
const TRACKING_START_KEY = 'tawakkul.trackingStart.v1';
const BACKUP_KEY = 'tawakkul.backup.v1';

const DEFAULT_SETTINGS: UserSettings = {
  themeMode: 'light',
  colorSource: 'prayer_time',
  customPalette: 'bronze_mosque',
  locationMode: 'manual',
  selectedCity: CITY_PRESETS[0],
  calculationMethod: 'Karachi',
  madhab: 'hanafi',
  language: 'en',
  fontSize: 'standard',
  reminderEnabled: false,
  reminderMinutesBefore: 15,
  reminderMode: 'sound',
  notificationTone: 'chime',
  respectRingerState: true,
  currentVersion: '1.1.0',
  simulateProhibited: false,
  simulateRinger: 'normal',
};

function loadSettings(): UserSettings {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY);
    return raw ? { ...DEFAULT_SETTINGS, ...(JSON.parse(raw) as Partial<UserSettings>) } : DEFAULT_SETTINGS;
  } catch {
    return DEFAULT_SETTINGS;
  }
}

function loadLog(): PrayerLog {
  try {
    const raw = localStorage.getItem(LOG_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as PrayerLog;
      if (parsed && Object.keys(parsed).length > 0) return parsed;
    }
    const backupRaw = localStorage.getItem(BACKUP_KEY);
    if (backupRaw) {
      const b = JSON.parse(backupRaw) as { log?: PrayerLog };
      if (b?.log && typeof b.log === 'object') return b.log;
    }
    return {};
  } catch {
    return {};
  }
}

function loadTrackingStartDate(): string {
  const today = formatDateKey(new Date());
  try {
    const existing = localStorage.getItem(TRACKING_START_KEY);
    if (existing) return existing;
    const backupRaw = localStorage.getItem(BACKUP_KEY);
    if (backupRaw) {
      const b = JSON.parse(backupRaw) as { trackingStartDate?: string };
      if (b?.trackingStartDate) {
        localStorage.setItem(TRACKING_START_KEY, b.trackingStartDate);
        return b.trackingStartDate;
      }
    }
    localStorage.setItem(TRACKING_START_KEY, today);
    return today;
  } catch {
    return today;
  }
}

export default function App() {
  const [tab, setTab] = useState<PhoneTab>('today');
  const [navCompact, setNavCompact] = useState(false);
  const lastScrollTopRef = useRef(0);
  const phoneScrollRef = useRef<HTMLDivElement | null>(null);
  const [scene, setScene] = useState<ScenePreviewId>('live');
  const [settings, setSettings] = useState<UserSettings>(loadSettings);
  const [prayerLog, setPrayerLog] = useState<PrayerLog>(loadLog);
  const [trackingStartDate, setTrackingStartDate] = useState<string>(loadTrackingStartDate);
  const [liveNow, setLiveNow] = useState<Date>(() => new Date());
  const [systemDark, setSystemDark] = useState<boolean>(() =>
    typeof window !== 'undefined' && window.matchMedia
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : false
  );
  const [toast, setToast] = useState<string | null>(null);
  const [notifBanner, setNotifBanner] = useState<{ title: string; body: string } | null>(null);
  const [driveUserEmail, setDriveUserEmail] = useState<string | null>(null);
  const [driveAuthLoading, setDriveAuthLoading] = useState(true);
  const [driveConnected, setDriveConnected] = useState(false);
  const [driveNeedsReauth, setDriveNeedsReauth] = useState(false);
  const [driveBusy, setDriveBusy] = useState(false);
  const [driveError, setDriveError] = useState<string | null>(null);
  const [driveMeta, setDriveMeta] = useState<DriveBackupMeta | null>(null);

  useEffect(() => {
    const id = window.setInterval(() => setLiveNow(new Date()), 1000);
    return () => window.clearInterval(id);
  }, []);

  useEffect(() => {
    if (!window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = (e: MediaQueryListEvent) => setSystemDark(e.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  useEffect(() => {
    try {
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // Ignore quota errors
    }
  }, [settings]);

  useEffect(() => {
    try {
      localStorage.setItem(LOG_KEY, JSON.stringify(prayerLog));
      localStorage.setItem(
        BACKUP_KEY,
        JSON.stringify({
          schemaVersion: 1,
          updatedAtMs: Date.now(),
          trackingStartDate,
          log: prayerLog,
          settings,
        })
      );
    } catch {
      // Ignore quota errors
    }
  }, [prayerLog, trackingStartDate, settings]);

  const baseSchedule = useMemo(
    () =>
      calculateDailySchedule(
        liveNow,
        settings.selectedCity,
        settings.calculationMethod,
        settings.madhab
      ),
    [
      liveNow.getFullYear(),
      liveNow.getMonth(),
      liveNow.getDate(),
      settings.selectedCity,
      settings.calculationMethod,
      settings.madhab,
    ]
  );

  const effectiveNow = useMemo(
    () => getSceneDate(scene, liveNow, baseSchedule),
    [scene, liveNow, baseSchedule]
  );

  const current = useMemo(
    () =>
      getCurrentWaqtInfo(
        effectiveNow,
        baseSchedule,
        settings.simulateProhibited || scene === 'zawal' || scene === 'sunrise'
      ),
    [effectiveNow, baseSchedule, settings.simulateProhibited, scene]
  );

  const isDark =
    settings.themeMode === 'dark' || (settings.themeMode === 'system' && systemDark);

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

  const notify = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast((prev) => (prev === msg ? null : prev)), 2600);
  }, []);

  const updateSettings = useCallback((patch: Partial<UserSettings>) => {
    haptics.segment();
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const setStatus = useCallback(
    (dateKey: string, waqt: WaqtId, status: PrayerStatus) => {
      if (dateKey === baseSchedule.dateKey && !isWaqtStarted(waqt, effectiveNow, baseSchedule)) {
        haptics.reject();
        const name = getWaqtLabel(waqt, baseSchedule.isFriday, t.waqts, t.jumma);
        notify(`${name} · ${t.startsAt} ${formatTime(baseSchedule[waqt], settings.language)}`);
        return;
      }
      haptics.forStatus(status);
      setPrayerLog((prev) => ({
        ...prev,
        [dateKey]: {
          ...(prev[dateKey] || {}),
          [waqt]: status,
        },
      }));
      const name = getWaqtLabel(waqt, baseSchedule.isFriday, t.waqts, t.jumma);
      notify(`${name} · ${t.statuses[status]}`);
    },
    [notify, t, baseSchedule, effectiveNow, settings.language]
  );

  const clearStatus = useCallback(
    (dateKey: string, waqt: WaqtId) => {
      if (dateKey === baseSchedule.dateKey && !isWaqtStarted(waqt, effectiveNow, baseSchedule)) {
        haptics.reject();
        const name = getWaqtLabel(waqt, baseSchedule.isFriday, t.waqts, t.jumma);
        notify(`${name} · ${t.startsAt} ${formatTime(baseSchedule[waqt], settings.language)}`);
        return;
      }
      haptics.tick();
      setPrayerLog((prev) => ({
        ...prev,
        [dateKey]: {
          ...(prev[dateKey] || {}),
          [waqt]: 'blank',
        },
      }));
      notify(
        settings.language === 'bn'
          ? 'খালি রাখা হয়েছে (হিসাবে ধরা হবে না)'
          : 'Left blank (excluded from stats)'
      );
    },
    [notify, settings.language, baseSchedule, effectiveNow, t]
  );

  const handleDriveError = useCallback(
    (err: unknown, fallback: string) => {
      haptics.reject();
      if (err instanceof DriveApiError && err.status === 401) {
        clearAccessToken();
        setDriveNeedsReauth(true);
        setDriveError(
          settings.language === 'bn'
            ? 'সেশনের মেয়াদ শেষ হয়েছে — আবার সাইন ইন করুন।'
            : 'Session expired — please reconnect Google Drive.'
        );
        return;
      }
      setDriveError(err instanceof Error ? err.message : fallback);
    },
    [settings.language]
  );

  const loadDriveMeta = useCallback(
    async (accessToken: string) => {
      setDriveBusy(true);
      setDriveError(null);
      try {
        const meta = await getDriveBackupMeta(accessToken);
        setDriveMeta(meta);
        setDriveNeedsReauth(false);
      } catch (err) {
        handleDriveError(err, 'Could not check Google Drive backups.');
      } finally {
        setDriveBusy(false);
      }
    },
    [handleDriveError]
  );

  useEffect(() => {
    const unsubscribe = initAuth(
      (signedInUser, accessToken) => {
        setDriveUserEmail(signedInUser.email || signedInUser.displayName || 'Google Account');
        setDriveConnected(true);
        setDriveNeedsReauth(false);
        setDriveAuthLoading(false);
        void loadDriveMeta(accessToken);
      },
      () => {
        setDriveUserEmail(null);
        setDriveConnected(false);
        setDriveMeta(null);
        setDriveAuthLoading(false);
      }
    );
    return unsubscribe;
  }, [loadDriveMeta]);

  const handleDriveSignIn = useCallback(async () => {
    setDriveBusy(true);
    setDriveError(null);
    try {
      const result = await googleSignIn();
      if (result) {
        setDriveUserEmail(result.user.email || result.user.displayName || 'Google Account');
        setDriveConnected(true);
        setDriveNeedsReauth(false);
        haptics.confirm();
        await loadDriveMeta(result.accessToken);
      }
    } catch (err) {
      haptics.reject();
      setDriveError(
        err instanceof Error
          ? err.message
          : 'Sign-in was cancelled or blocked. Please allow pop-ups and try again.'
      );
    } finally {
      setDriveBusy(false);
    }
  }, [loadDriveMeta]);

  const handleDriveSignOut = useCallback(async () => {
    await logout();
    setDriveUserEmail(null);
    setDriveConnected(false);
    setDriveNeedsReauth(false);
    setDriveMeta(null);
    setDriveError(null);
    notify(settings.language === 'bn' ? 'গুগল ড্রাইভ বিচ্ছিন্ন হয়েছে' : 'Google Drive disconnected');
  }, [notify, settings.language]);

  const handleDriveRefresh = useCallback(async () => {
    const token = await getAccessToken();
    if (!token) {
      setDriveNeedsReauth(true);
      return;
    }
    await loadDriveMeta(token);
  }, [loadDriveMeta]);

  const handleDriveBackup = useCallback(async () => {
    const token = await getAccessToken();
    if (!token) {
      setDriveNeedsReauth(true);
      return;
    }
    setDriveBusy(true);
    setDriveError(null);
    try {
      const payload = buildUnifiedBackupPayload(trackingStartDate, prayerLog, settings);
      const updated = await uploadDriveBackup(token, payload, driveMeta?.id);
      setDriveMeta(updated);
      haptics.confirm();
      notify(
        settings.language === 'bn'
          ? 'গুগল ড্রাইভে ব্যাকআপ সম্পন্ন হয়েছে'
          : 'Backed up to Google Drive app data'
      );
    } catch (err) {
      handleDriveError(err, 'Backup to Google Drive failed.');
    } finally {
      setDriveBusy(false);
    }
  }, [trackingStartDate, prayerLog, settings, driveMeta, notify, handleDriveError]);

  const handleDriveRestore = useCallback(async () => {
    if (!driveMeta?.id) return;
    const token = await getAccessToken();
    if (!token) {
      setDriveNeedsReauth(true);
      return;
    }
    setDriveBusy(true);
    setDriveError(null);
    try {
      const raw = await downloadDriveBackup(token, driveMeta.id);
      const parsed = parseUnifiedBackupPayload(raw);
      if (parsed.recordCount > 0 || Object.keys(parsed.log).length > 0) {
        setPrayerLog((prev) => ({ ...prev, ...parsed.log }));
      }
      if (parsed.trackingStartDate) {
        setTrackingStartDate(parsed.trackingStartDate);
        localStorage.setItem(TRACKING_START_KEY, parsed.trackingStartDate);
      }
      if (parsed.settings && typeof parsed.settings === 'object') {
        setSettings((prev) => ({ ...prev, ...parsed.settings }));
      }
      haptics.confirm();
      notify(
        settings.language === 'bn'
          ? `${formatNumber(parsed.recordCount, settings.language)}টি এন্ট্রি রিস্টোর হয়েছে`
          : `Restored ${parsed.recordCount} prayer records`
      );
    } catch (err) {
      handleDriveError(err, 'Restore from Google Drive failed.');
    } finally {
      setDriveBusy(false);
    }
  }, [driveMeta, notify, settings.language, handleDriveError]);

  const handleDriveDelete = useCallback(async () => {
    if (!driveMeta?.id) return;
    const token = await getAccessToken();
    if (!token) {
      setDriveNeedsReauth(true);
      return;
    }
    setDriveBusy(true);
    setDriveError(null);
    try {
      await deleteDriveBackup(token, driveMeta.id);
      setDriveMeta(null);
      haptics.confirm();
      notify(
        settings.language === 'bn'
          ? 'গুগল ড্রাইভ ব্যাকআপ মুছে ফেলা হয়েছে'
          : 'Google Drive backup deleted'
      );
    } catch (err) {
      handleDriveError(err, 'Could not delete Google Drive backup.');
    } finally {
      setDriveBusy(false);
    }
  }, [driveMeta, notify, settings.language, handleDriveError]);

  const exportBackup = useCallback(() => {
    const payload = JSON.stringify(
      buildUnifiedBackupPayload(trackingStartDate, prayerLog, settings),
      null,
      2
    );
    const blob = new Blob([payload], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `tawakkul-backup-${formatDateKey(new Date())}.json`;
    a.click();
    URL.revokeObjectURL(url);
    haptics.confirm();
    notify(settings.language === 'bn' ? 'ব্যাকআপ এক্সপোর্ট হয়েছে' : 'Backup exported');
  }, [prayerLog, trackingStartDate, settings, notify]);

  const importBackup = useCallback(
    (file: File) => {
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const parsed = parseUnifiedBackupPayload(JSON.parse(String(reader.result)));
          if (Object.keys(parsed.log).length > 0) {
            setPrayerLog((prev) => ({ ...prev, ...parsed.log }));
          }
          if (parsed.trackingStartDate) {
            setTrackingStartDate(parsed.trackingStartDate);
            localStorage.setItem(TRACKING_START_KEY, parsed.trackingStartDate);
          }
          if (parsed.settings && typeof parsed.settings === 'object') {
            setSettings((prev) => ({ ...prev, ...parsed.settings }));
          }
          haptics.confirm();
          notify(settings.language === 'bn' ? 'ব্যাকআপ রিস্টোর হয়েছে' : 'Backup restored');
        } catch {
          haptics.reject();
          notify(settings.language === 'bn' ? 'ফাইল পড়া যায়নি' : "Couldn't read backup file");
        }
      };
      reader.readAsText(file);
    },
    [notify, settings.language]
  );

  const previewNotification = useCallback(() => {
    playNotificationPreview(
      settings.reminderMode,
      settings.notificationTone,
      settings.respectRingerState,
      settings.simulateRinger
    );
    const activeName = getWaqtLabel(current.activeWaqt, baseSchedule.isFriday, t.waqts, t.jumma);
    const title = `${activeName} ending in ${formatNumber(settings.reminderMinutesBefore, settings.language)} min`;
    const body =
      settings.language === 'bn'
        ? 'সময় শেষ হওয়ার আগে নামাজ আদায় করুন।'
        : 'Take a quiet moment to complete your prayer.';
    setNotifBanner({ title, body });
    window.setTimeout(() => setNotifBanner(null), 3800);
  }, [settings, current.activeWaqt, baseSchedule.isFriday, t]);

  const statusClock = `${formatNumber(effectiveNow.getHours() % 12 || 12, settings.language)}:${formatNumber(String(effectiveNow.getMinutes()).padStart(2, '0'), settings.language)}`;

  const navItems: Array<{ id: PhoneTab; label: string; icon: typeof Clock }> = [
    { id: 'today', label: t.nav.today, icon: Clock },
    { id: 'tracker', label: t.nav.tracker, icon: BarChart3 },
    { id: 'qibla', label: t.nav.qibla, icon: Compass },
    { id: 'settings', label: t.nav.settings, icon: Settings },
  ];

  return (
    <MotionConfig reducedMotion="user">
      <div className="min-h-screen m3-canvas">
        <div className="mx-auto max-w-[1440px] px-3 py-4 sm:px-5 lg:px-8 lg:py-6">
          <div className="mb-4 flex flex-wrap items-baseline justify-between gap-2">
            <h1 className="font-display text-xl sm:text-2xl lg:text-3xl font-extrabold tracking-tight">
              {t.appName}
            </h1>
            <p className="text-[11px] sm:text-xs font-medium m3-text-muted">
              Pixel 8a · Material 3 Expressive · com.tawakkul.app
            </p>
          </div>

          <div className="grid grid-cols-1 gap-5 md:grid-cols-[328px_minmax(0,1fr)] lg:grid-cols-[364px_minmax(0,1fr)] xl:grid-cols-[400px_minmax(0,1fr)] lg:gap-7 items-start">
            {/* LEFT STAGE: Authentic Interactive Pixel 8a Frame */}
            <div className="mx-auto w-full max-w-[400px] md:max-w-none md:sticky md:top-4">
              <div
                className="relative rounded-[42px] lg:rounded-[48px] p-[9px] lg:p-[11px] shadow-[0_28px_70px_-24px_rgba(0,0,0,0.42)]"
                style={{
                  background: 'linear-gradient(155deg, #2d2c30 0%, #161618 100%)',
                }}
              >
                <div
                  className="relative flex h-[690px] lg:h-[748px] flex-col overflow-hidden rounded-[34px] lg:rounded-[38px]"
                  style={{
                    backgroundColor: 'var(--m3-surface)',
                    color: 'var(--m3-on-surface)',
                  }}
                >
                  {/* Pixel 8a Status Bar + Punch-Hole Camera */}
                  <div className="relative z-20 flex h-10 shrink-0 items-center justify-between px-6 pt-1 text-[11px] font-bold">
                    <span className="font-mono-num">{statusClock}</span>
                    <div className="h-4 w-4 rounded-full bg-black shadow-inner" aria-hidden="true" />
                    <div className="flex items-center gap-1.5">
                      <Wifi className="h-3.5 w-3.5" />
                      <span className="font-mono-num text-[10px]">5G</span>
                    </div>
                  </div>

                  {/* Heads-Up Notification Preview Banner */}
                  <AnimatePresence>
                    {notifBanner ? (
                      <motion.div
                        initial={{ opacity: 0, y: -64, scale: 0.94 }}
                        animate={{ opacity: 1, y: 0, scale: 1 }}
                        exit={{ opacity: 0, y: -64, scale: 0.94 }}
                        transition={M3_SPATIAL_SPRING}
                        className="absolute top-11 left-3 right-3 z-50 flex items-start gap-3 rounded-[24px] p-3.5 shadow-xl"
                        style={{
                          backgroundColor: 'var(--m3-primary-container)',
                          color: 'var(--m3-on-primary-container)',
                        }}
                      >
                        <div
                          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full"
                          style={{
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }}
                        >
                          <BellRing className="h-4 w-4" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <p className="text-[11px] font-bold opacity-70">{t.appName} · now</p>
                          <p className="font-display text-xs font-extrabold leading-snug">
                            {notifBanner.title}
                          </p>
                          <p className="text-[11px] opacity-85">{notifBanner.body}</p>
                        </div>
                      </motion.div>
                    ) : null}
                  </AnimatePresence>

                  {/* Scrollable Phone Content flows edge-to-edge behind, around & beneath the floating pill */}
                  <div
                    ref={phoneScrollRef}
                    onScroll={(e) => {
                      const cur = e.currentTarget.scrollTop;
                      const delta = cur - lastScrollTopRef.current;
                      if (cur < 36) setNavCompact(false);
                      else if (delta > 12) setNavCompact(true);
                      else if (delta < -12) setNavCompact(false);
                      lastScrollTopRef.current = cur;
                    }}
                    className="flex-1 overflow-y-auto no-scrollbar px-4 pt-1 pb-24"
                  >
                    <AnimatePresence mode="wait">
                      <motion.div
                        key={tab}
                        initial={{ opacity: 0, y: 10 }}
                        animate={{ opacity: 1, y: 0 }}
                        exit={{ opacity: 0, y: -8 }}
                        transition={M3_SPATIAL_SPRING}
                      >
                        {tab === 'today' ? (
                          <PhoneToday
                            now={effectiveNow}
                            schedule={baseSchedule}
                            current={current}
                            settings={settings}
                            log={prayerLog}
                            isDark={isDark}
                            t={t}
                            onSetStatus={setStatus}
                            onClearStatus={clearStatus}
                            onOpenSettings={() => setTab('settings')}
                          />
                        ) : null}

                        {tab === 'tracker' ? (
                          <PhoneTracker
                            now={effectiveNow}
                            schedule={baseSchedule}
                            log={prayerLog}
                            trackingStartDate={trackingStartDate}
                            lang={settings.language}
                            t={t}
                            onSetStatus={setStatus}
                            onClearStatus={clearStatus}
                          />
                        ) : null}

                        {tab === 'qibla' ? (
                          <PhoneQibla
                            city={settings.selectedCity}
                            lang={settings.language}
                            t={t}
                          />
                        ) : null}

                        {tab === 'settings' ? (
                          <PhoneSettings
                            settings={settings}
                            t={t}
                            onUpdate={updateSettings}
                            onNotify={notify}
                            onPreviewNotification={previewNotification}
                            onExportBackup={exportBackup}
                            onImportBackup={importBackup}
                            driveUserEmail={driveUserEmail}
                            driveConnected={driveConnected}
                            driveAuthLoading={driveAuthLoading}
                            driveBusy={driveBusy}
                            driveNeedsReauth={driveNeedsReauth}
                            driveError={driveError}
                            driveMeta={driveMeta}
                            localRecordCount={countLogRecords(prayerLog)}
                            onDriveSignIn={() => void handleDriveSignIn()}
                            onDriveSignOut={() => void handleDriveSignOut()}
                            onDriveRefresh={() => void handleDriveRefresh()}
                            onDriveBackup={() => void handleDriveBackup()}
                            onDriveRestore={() => void handleDriveRestore()}
                            onDriveDelete={() => void handleDriveDelete()}
                          />
                        ) : null}
                      </motion.div>
                    </AnimatePresence>
                  </div>

                  {/* Standalone Floating Pill — zero opaque backdrop around or underneath it */}
                  <div className="pointer-events-none absolute inset-x-0 bottom-4 z-20 flex justify-center">
                    <motion.nav
                      layout
                      transition={M3_FAST_SPRING}
                      aria-label="Phone navigation"
                      className="pointer-events-auto flex h-[54px] items-center gap-1 rounded-full p-1 shadow-xl backdrop-blur-md"
                      style={{
                        backgroundColor:
                          'color-mix(in srgb, var(--m3-surface-container-highest) 94%, transparent)',
                      }}
                    >
                      {navItems.map((item) => {
                        const Icon = item.icon;
                        const active = tab === item.id;
                        return (
                          <motion.button
                            key={item.id}
                            layout
                            type="button"
                            whileTap={{ scale: 0.93 }}
                            transition={M3_FAST_SPRING}
                            onClick={() => {
                              if (!active) {
                                haptics.press();
                                setNavCompact(false);
                                lastScrollTopRef.current = 0;
                                if (phoneScrollRef.current) phoneScrollRef.current.scrollTop = 0;
                                setTab(item.id);
                              } else {
                                haptics.tick();
                              }
                            }}
                            aria-label={item.label}
                            title={item.label}
                            className={`relative flex h-[46px] items-center justify-center rounded-full cursor-pointer whitespace-nowrap ${
                              active && !navCompact ? 'px-4' : 'w-[46px]'
                            }`}
                            style={{
                              color: active
                                ? 'var(--m3-on-primary)'
                                : 'var(--m3-on-surface-variant)',
                            }}
                          >
                            {active ? (
                              <motion.span
                                layoutId="pixel-floating-nav"
                                transition={M3_FAST_SPRING}
                                className="absolute inset-0 rounded-full"
                                style={{ backgroundColor: 'var(--m3-primary)' }}
                              />
                            ) : null}
                            <Icon className="relative z-10 h-5 w-5 shrink-0" />
                            <AnimatePresence initial={false} mode="popLayout">
                              {active && !navCompact ? (
                                <motion.span
                                  key={`${item.id}-label`}
                                  initial={{ opacity: 0, width: 0, marginLeft: 0 }}
                                  animate={{ opacity: 1, width: 'auto', marginLeft: 7 }}
                                  exit={{ opacity: 0, width: 0, marginLeft: 0 }}
                                  transition={M3_FAST_SPRING}
                                  className="relative z-10 overflow-hidden text-xs font-bold leading-none"
                                >
                                  {item.label}
                                </motion.span>
                              ) : null}
                            </AnimatePresence>
                          </motion.button>
                        );
                      })}
                    </motion.nav>
                  </div>

                  {/* Phone-Scoped Modal / Bottom Sheet Mount */}
                  <div id="pixel-screen-overlay" className="pointer-events-none absolute inset-0 z-40" />

                  {/* Pixel 8a Gesture Handle */}
                  <div className="pointer-events-none absolute bottom-1.5 left-1/2 z-30 h-1 w-28 -translate-x-1/2 rounded-full bg-current opacity-25" />

                  {/* In-Phone Snackbar Toast */}
                  <AnimatePresence>
                    {toast ? (
                      <motion.div
                        initial={{ opacity: 0, y: 14, scale: 0.92 }}
                        animate={{ opacity: 1, y: 0, scale: 1 }}
                        exit={{ opacity: 0, y: 10, scale: 0.92 }}
                        transition={M3_FAST_SPRING}
                        role="status"
                        className="absolute bottom-20 left-4 right-4 z-40 rounded-2xl px-4 py-2.5 text-center text-xs font-bold shadow-lg"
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
              </div>
            </div>

            {/* RIGHT STAGE: Live Synced Pixel 8a Widget & Scene Showcase */}
            <div className="min-w-0">
              <WidgetShowcase
                now={effectiveNow}
                schedule={baseSchedule}
                current={current}
                settings={settings}
                log={prayerLog}
                lang={settings.language}
                t={t}
                scene={scene}
                isDark={isDark}
                onSceneChange={setScene}
                onSetStatus={setStatus}
                onToggleDark={() => updateSettings({ themeMode: isDark ? 'light' : 'dark' })}
                onToggleLang={() =>
                  updateSettings({ language: settings.language === 'en' ? 'bn' : 'en' })
                }
              />
            </div>
          </div>
        </div>
      </div>
    </MotionConfig>
  );
}
