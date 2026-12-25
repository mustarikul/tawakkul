import { motion } from 'framer-motion';
import { CheckCircle2, Clock3, Navigation2, XCircle } from 'lucide-react';
import type { TranslationPack } from '../lib/i18n';
import {
  WAQT_ORDER,
  calculateQibla,
  formatDurationHMS,
  formatNumber,
  formatTime,
} from '../lib/prayerEngine';
import type {
  CurrentWaqtInfo,
  DailyPrayerSchedule,
  LanguageId,
  PrayerLog,
  PrayerStatus,
  UserSettings,
  WaqtId,
} from '../lib/types';
import { M3_SNAPPY, MosqueArchGlyph, WavyProgressBar } from './ExpressiveMotion';

interface WidgetsViewProps {
  schedule: DailyPrayerSchedule;
  current: CurrentWaqtInfo;
  settings: UserSettings;
  log: PrayerLog;
  lang: LanguageId;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
}

const ICON_SRC = '/assets/aistudio/Gemini_Generated_Image_32b1565574db5f57_d19212eb.jpeg';

export function WidgetsView({
  schedule,
  current,
  settings,
  log,
  lang,
  t,
  onSetStatus,
}: WidgetsViewProps) {
  const todayLog = log[schedule.dateKey] || {};
  const qibla = calculateQibla(settings.selectedCity.lat, settings.selectedCity.lng);

  const waqtTimes: Record<WaqtId, Date> = {
    fajr: schedule.fajr,
    dhuhr: schedule.dhuhr,
    asr: schedule.asr,
    maghrib: schedule.maghrib,
    isha: schedule.isha,
  };

  return (
    <div className="space-y-6 pb-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{t.widgets.title}</h1>
        <p className="mt-1 max-w-2xl text-sm m3-text-muted">{t.widgets.subtitle}</p>
      </div>

      {/* Interactive Widget Preview Grid */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 items-stretch">
        {/* Widget 1: Quick Waqt Tracker (4x2) */}
        <article className="lg:col-span-6 rounded-[2rem] p-6 m3-card flex flex-col justify-between gap-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold m3-text-muted">{t.widgets.quickTracker}</h2>
            <span className="text-xs font-mono-num m3-text-muted">com.tawakkul.app</span>
          </div>

          {/* Simulated Pixel 8a Home Widget */}
          <div
            className="rounded-[28px] p-5 shadow-sm border"
            style={{
              backgroundColor: 'var(--m3-surface-container-highest)',
              borderColor: 'var(--m3-outline-variant)',
            }}
          >
            <div className="flex items-center justify-between gap-3">
              <div>
                <p className="text-xs font-medium m3-text-muted">{t.statuses.active}</p>
                <p className="text-xl font-bold">{t.waqts[current.activeWaqt]}</p>
              </div>
              <span className="font-mono-num text-sm font-semibold m3-text-primary">
                {formatDurationHMS(current.remainingMs, lang)}
              </span>
            </div>

            <div className="mt-4 grid grid-cols-3 gap-2">
              {([
                { id: 'in_time' as const, icon: CheckCircle2 },
                { id: 'qaza' as const, icon: Clock3 },
                { id: 'missed' as const, icon: XCircle },
              ]).map((item) => {
                const active = todayLog[current.activeWaqt] === item.id;
                const Icon = item.icon;
                return (
                  <motion.button
                    key={item.id}
                    type="button"
                    whileTap={{ scale: 0.94 }}
                    transition={M3_SNAPPY}
                    onClick={() => onSetStatus(schedule.dateKey, current.activeWaqt, item.id)}
                    className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-2xl px-2 py-2 text-xs font-semibold cursor-pointer whitespace-nowrap"
                    style={
                      active
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : {
                            backgroundColor: 'var(--m3-surface)',
                            color: 'var(--m3-on-surface)',
                          }
                    }
                  >
                    <Icon className="h-3.5 w-3.5 shrink-0" />
                    <span>{t.statuses[item.id]}</span>
                  </motion.button>
                );
              })}
            </div>
          </div>
        </article>

        {/* Widget 2: Live Countdown Hero (4x2) */}
        <article className="lg:col-span-6 rounded-[2rem] p-6 m3-card flex flex-col justify-between gap-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold m3-text-muted">{t.widgets.countdownWidget}</h2>
            <span className="text-xs m3-text-muted">{settings.selectedCity.name}</span>
          </div>

          <div
            className="rounded-[28px] p-5 shadow-sm border space-y-3"
            style={{
              backgroundColor: 'var(--m3-primary-container)',
              color: 'var(--m3-on-primary-container)',
              borderColor: 'color-mix(in srgb, var(--m3-primary) 24%, transparent)',
            }}
          >
            <div className="flex items-center justify-between">
              <span className="text-sm font-bold">{t.waqts[current.activeWaqt]}</span>
              <span className="text-xs opacity-80">
                {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
              </span>
            </div>
            <p className="font-mono-num text-3xl font-semibold">
              {formatDurationHMS(current.remainingMs, lang)}
            </p>
            <WavyProgressBar progress={current.progress} height={18} ariaLabel="Widget countdown" />
            <div className="flex items-center justify-between text-xs opacity-85 pt-0.5">
              <span>
                {t.extras.sunrise}: {formatTime(schedule.sunrise, lang)}
              </span>
              <span>
                {t.extras.iftar}: {formatTime(schedule.iftar, lang)}
              </span>
            </div>
          </div>
        </article>

        {/* Widget 3: Daily Prayer Timetable (4x3) */}
        <article className="lg:col-span-7 rounded-[2rem] p-6 m3-card flex flex-col justify-between gap-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold m3-text-muted">{t.widgets.timetableWidget}</h2>
            <span className="text-xs m3-text-muted">
              {formatNumber(schedule.hijri.day, lang)} {t.hijriMonths[schedule.hijri.monthIndex]}
            </span>
          </div>

          <div
            className="rounded-[28px] p-5 border divide-y m3-border"
            style={{
              backgroundColor: 'var(--m3-surface-container-highest)',
              borderColor: 'var(--m3-outline-variant)',
            }}
          >
            {WAQT_ORDER.map((w) => {
              const active = w === current.activeWaqt;
              return (
                <div
                  key={w}
                  className={`flex items-center justify-between py-2.5 px-3 rounded-xl ${
                    active ? 'font-bold' : ''
                  }`}
                  style={
                    active
                      ? {
                          backgroundColor: 'var(--m3-primary)',
                          color: 'var(--m3-on-primary)',
                        }
                      : undefined
                  }
                >
                  <span className="text-sm">{t.waqts[w]}</span>
                  <span className="font-mono-num text-sm">{formatTime(waqtTimes[w], lang)}</span>
                </div>
              );
            })}
          </div>
        </article>

        {/* Widget 4: Compact Qibla & Dates (2x2) */}
        <article className="lg:col-span-5 rounded-[2rem] p-6 m3-card flex flex-col justify-between gap-4">
          <h2 className="text-sm font-semibold m3-text-muted">{t.widgets.compactQibla}</h2>

          <div className="flex items-center justify-center flex-1 py-2">
            <div
              className="flex h-44 w-44 flex-col items-center justify-between rounded-[36px] p-5 border text-center"
              style={{
                backgroundColor: 'var(--m3-surface-container-highest)',
                borderColor: 'var(--m3-outline-variant)',
              }}
            >
              <span className="text-xs font-medium m3-text-muted">{t.nav.qibla}</span>
              <div
                className="flex h-16 w-16 items-center justify-center rounded-full"
                style={{
                  backgroundColor: 'var(--m3-primary-container)',
                  color: 'var(--m3-on-primary-container)',
                }}
              >
                <Navigation2
                  className="h-7 w-7"
                  style={{ transform: `rotate(${qibla.bearing}deg)` }}
                />
              </div>
              <span className="font-mono-num text-sm font-semibold">
                {formatNumber(Math.round(qibla.bearing), lang)}° ·{' '}
                {formatNumber(schedule.hijri.day, lang)} {t.hijriMonths[schedule.hijri.monthIndex].slice(0, 3)}
              </span>
            </div>
          </div>
        </article>
      </div>

      {/* Adaptive & Themed Home Screen App Icon Preview */}
      <section className="rounded-[2rem] p-6 sm:p-8 m3-card">
        <div className="flex flex-col gap-6 md:flex-row md:items-center md:justify-between">
          <div className="max-w-xl space-y-1.5">
            <h2 className="text-lg font-bold tracking-tight">{t.widgets.adaptiveIcon}</h2>
            <p className="text-sm m3-text-muted">{t.widgets.adaptiveIconNote}</p>
          </div>

          <div className="flex flex-wrap items-center gap-6">
            {/* Full Color Adaptive Icon (exact user asset) */}
            <div className="flex flex-col items-center gap-2">
              <div className="h-20 w-20 overflow-hidden rounded-[22px] shadow-md bg-[#b67b36]">
                <img
                  src={ICON_SRC}
                  alt="Tawakkul full color adaptive icon"
                  referrerPolicy="no-referrer"
                  className="h-full w-full object-cover scale-125"
                />
              </div>
              <span className="text-xs m3-text-muted">Default</span>
            </div>

            {/* Pixel 8a Themed / Monochrome Icon synced to active M3 Expressive theme */}
            <div className="flex flex-col items-center gap-2">
              <div
                className="flex h-20 w-20 items-center justify-center rounded-full shadow-sm"
                style={{
                  backgroundColor: 'var(--m3-primary-container)',
                  color: 'var(--m3-on-primary-container)',
                }}
              >
                <MosqueArchGlyph className="h-12 w-12" color="currentColor" />
              </div>
              <span className="text-xs m3-text-muted">Themed</span>
            </div>

            {/* Squircle Dark Home Icon */}
            <div className="flex flex-col items-center gap-2">
              <div
                className="flex h-20 w-20 items-center justify-center rounded-[26px] shadow-sm"
                style={{
                  backgroundColor: 'var(--m3-primary)',
                  color: 'var(--m3-on-primary)',
                }}
              >
                <MosqueArchGlyph className="h-12 w-12" color="currentColor" />
              </div>
              <span className="text-xs m3-text-muted">Monochrome</span>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
