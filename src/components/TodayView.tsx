import { motion } from 'framer-motion';
import {
  AlertTriangle,
  Bell,
  CheckCircle2,
  Clock3,
  MapPin,
  MoonStar,
  Sun,
  Sunrise,
  Sunset,
  XCircle,
} from 'lucide-react';
import { useMemo } from 'react';
import type { TranslationPack } from '../lib/i18n';
import {
  WAQT_ORDER,
  formatDurationHMS,
  formatNumber,
  formatTime,
  isWaqtEnded,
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
import { M3_SNAPPY, M3_SPRING, WavyProgressBar } from './ExpressiveMotion';

interface TodayViewProps {
  now: Date;
  schedule: DailyPrayerSchedule;
  current: CurrentWaqtInfo;
  settings: UserSettings;
  log: PrayerLog;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
  onOpenSettings: () => void;
  onTestReminder: () => void;
}

const STATUS_ICON = {
  in_time: CheckCircle2,
  qaza: Clock3,
  missed: XCircle,
};

export function TodayView({
  now,
  schedule,
  current,
  settings,
  log,
  t,
  onSetStatus,
  onOpenSettings,
  onTestReminder,
}: TodayViewProps) {
  const lang: LanguageId = settings.language;
  const todayLog = log[schedule.dateKey] || {};

  const gregorianStr = useMemo(() => {
    const dayName = t.days[now.getDay()];
    const monthName = t.months[now.getMonth()];
    return `${dayName}, ${formatNumber(now.getDate(), lang)} ${monthName} ${formatNumber(now.getFullYear(), lang)}`;
  }, [now, t, lang]);

  const hijriStr = useMemo(() => {
    const h = schedule.hijri;
    return `${formatNumber(h.day, lang)} ${t.hijriMonths[h.monthIndex]} ${formatNumber(h.year, lang)} ${lang === 'bn' ? 'হিজরি' : 'AH'}`;
  }, [schedule.hijri, t, lang]);

  const waqtTimes: Record<WaqtId, Date> = {
    fajr: schedule.fajr,
    dhuhr: schedule.dhuhr,
    asr: schedule.asr,
    maghrib: schedule.maghrib,
    isha: schedule.isha,
  };

  const waqtEnds: Record<WaqtId, Date> = {
    fajr: schedule.sunrise,
    dhuhr: schedule.asr,
    asr: schedule.maghrib,
    maghrib: schedule.isha,
    isha: schedule.nextFajr,
  };

  const cycleStatus = (waqt: WaqtId) => {
    const existing = todayLog[waqt];
    const next: PrayerStatus =
      !existing ? 'in_time' : existing === 'in_time' ? 'qaza' : existing === 'qaza' ? 'missed' : 'in_time';
    onSetStatus(schedule.dateKey, waqt, next);
  };

  const getEffectiveStatus = (waqt: WaqtId): PrayerStatus | null => {
    if (todayLog[waqt]) return todayLog[waqt]!;
    if (isWaqtEnded(waqt, now, schedule)) return 'missed';
    return null;
  };

  return (
    <div className="space-y-6 pb-8">
      {/* Location & Dual Calendar Header */}
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div className="space-y-1">
          <button
            type="button"
            onClick={onOpenSettings}
            className="inline-flex min-h-[36px] items-center gap-1.5 text-sm font-medium m3-text-primary hover:underline cursor-pointer"
          >
            <MapPin className="h-4 w-4 shrink-0" />
            <span>
              {settings.selectedCity.name}, {settings.selectedCity.country}
            </span>
          </button>
          <h1
            className="text-2xl font-bold tracking-tight sm:text-3xl"
            style={{ textWrap: 'balance' }}
          >
            {gregorianStr}
          </h1>
          <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-sm m3-text-muted">
            <span>{hijriStr}</span>
            <span aria-hidden="true">·</span>
            <span>{settings.calculationMethod}</span>
            <span aria-hidden="true">·</span>
            <span>{settings.madhab === 'hanafi' ? t.settings.hanafi.split(' ')[0] : "Shafi'i"}</span>
          </div>
        </div>

        <button
          type="button"
          onClick={onTestReminder}
          className="inline-flex min-h-[44px] w-fit items-center gap-2 rounded-full px-5 py-2 text-sm font-semibold m3-card hover:opacity-90 active:scale-[0.98] whitespace-nowrap shrink-0 cursor-pointer"
        >
          <Bell className="h-4 w-4 m3-text-primary shrink-0" />
          <span>
            {formatNumber(settings.reminderMinutesBefore, lang)}m {lang === 'bn' ? 'আগে রিমাইন্ডার' : 'reminder'}
          </span>
        </button>
      </div>

      {/* Prohibited Time Burgundy Banner */}
      {current.prohibited ? (
        <motion.div
          initial={{ opacity: 0, y: -10, scale: 0.98 }}
          animate={{ opacity: 1, y: 0, scale: 1 }}
          transition={M3_SPRING}
          className="flex flex-col gap-3 rounded-3xl p-5 sm:flex-row sm:items-center sm:justify-between"
          style={{
            backgroundColor: 'var(--m3-primary-container)',
            color: 'var(--m3-on-primary-container)',
          }}
        >
          <div className="flex items-start gap-3">
            <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0" />
            <div>
              <p className="font-bold">{t.hero.prohibitedTitle}</p>
              <p className="text-sm opacity-90">
                {t.hero.prohibitedReasons[current.prohibited]}
              </p>
            </div>
          </div>
          {current.prohibitedEndsAt ? (
            <span className="font-mono-num text-sm font-semibold whitespace-nowrap shrink-0">
              {t.hero.endsAt} {formatTime(current.prohibitedEndsAt, lang)}
            </span>
          ) : null}
        </motion.div>
      ) : null}

      {/* Hero Countdown Card with M3 Expressive Wavy Progress */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-12 items-stretch">
        <motion.section
          layout
          transition={M3_SPRING}
          className="lg:col-span-7 flex flex-col justify-between rounded-[2rem] p-6 sm:p-8 m3-card-elevated"
        >
          <div className="space-y-4">
            <div className="flex items-center justify-between gap-4">
              <div className="flex items-center gap-2 text-sm font-medium m3-text-muted">
                <span>{t.hero.timeRemaining}</span>
                <span aria-hidden="true">·</span>
                <span className="font-semibold m3-text-primary">{t.waqts[current.activeWaqt]}</span>
              </div>
              <span className="text-xs font-medium m3-text-muted whitespace-nowrap shrink-0">
                {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
              </span>
            </div>

            <div className="flex flex-wrap items-baseline justify-between gap-4">
              <p
                className="font-mono-num text-4xl font-semibold tracking-tight sm:text-6xl"
                style={{ color: 'var(--m3-on-surface)' }}
              >
                {formatDurationHMS(current.remainingMs, lang)}
              </p>
              <p className="text-sm m3-text-muted">
                {t.hero.nextWaqt}:{' '}
                <strong className="font-semibold" style={{ color: 'var(--m3-on-surface)' }}>
                  {t.waqts[current.nextWaqt]}
                </strong>{' '}
                · {formatTime(current.nextWaqtStart, lang)}
              </p>
            </div>

            <div className="pt-2">
              <WavyProgressBar
                progress={current.progress}
                height={24}
                ariaLabel={`${t.hero.waqtProgress}: ${t.waqts[current.activeWaqt]}`}
              />
              <div className="mt-1.5 flex items-center justify-between text-xs m3-text-muted font-mono-num">
                <span>{formatTime(current.windowStart, lang)}</span>
                <span>{formatNumber(Math.round(current.progress * 100), lang)}%</span>
                <span>{formatTime(current.windowEnd, lang)}</span>
              </div>
            </div>
          </div>

          {/* Quick Status Buttons for Active Waqt */}
          <div className="mt-6 pt-5 border-t m3-border flex flex-wrap items-center justify-between gap-3">
            <span className="text-sm font-medium m3-text-muted">{t.hero.markNow}</span>
            <div className="flex flex-wrap items-center gap-2">
              {(['in_time', 'qaza', 'missed'] as PrayerStatus[]).map((status) => {
                const active = todayLog[current.activeWaqt] === status;
                const Icon = STATUS_ICON[status];
                return (
                  <motion.button
                    key={status}
                    type="button"
                    whileTap={{ scale: 0.94 }}
                    transition={M3_SNAPPY}
                    onClick={() => onSetStatus(schedule.dateKey, current.activeWaqt, status)}
                    className="inline-flex min-h-[44px] items-center gap-2 rounded-full px-4 py-2 text-sm font-semibold whitespace-nowrap shrink-0 cursor-pointer"
                    style={
                      active
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : {
                            backgroundColor: 'var(--m3-surface-container-highest)',
                            color: 'var(--m3-on-surface)',
                          }
                    }
                  >
                    <Icon className="h-4 w-4 shrink-0" />
                    <span>{t.statuses[status]}</span>
                  </motion.button>
                );
              })}
            </div>
          </div>
        </motion.section>

        {/* Sun & Fasting Key Times (Sunrise, Sunset, Sahri, Iftar) */}
        <section className="lg:col-span-5 grid grid-cols-2 gap-4">
          {[
            { id: 'sunrise', label: t.extras.sunrise, time: schedule.sunrise, icon: Sunrise },
            { id: 'sunset', label: t.extras.sunset, time: schedule.maghrib, icon: Sunset },
            { id: 'sahri', label: t.extras.sahri, time: schedule.sahriEnd, icon: MoonStar },
            { id: 'iftar', label: t.extras.iftar, time: schedule.iftar, icon: Sun },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <motion.div
                key={item.id}
                whileHover={{ y: -2 }}
                transition={M3_SNAPPY}
                className="flex flex-col justify-between rounded-[1.75rem] p-5 m3-card"
              >
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium m3-text-muted">{item.label}</span>
                  <div
                    className="flex h-9 w-9 items-center justify-center rounded-2xl"
                    style={{
                      backgroundColor: 'var(--m3-primary-container)',
                      color: 'var(--m3-on-primary-container)',
                    }}
                  >
                    <Icon className="h-4 w-4" />
                  </div>
                </div>
                <p className="mt-4 font-mono-num text-xl font-semibold sm:text-2xl">
                  {formatTime(item.time, lang)}
                </p>
              </motion.div>
            );
          })}
        </section>
      </div>

      {/* Five Daily Waqts Timetable & One-Tap Tracking */}
      <section className="rounded-[2rem] p-4 sm:p-6 m3-card">
        <div className="mb-4 flex items-center justify-between px-2">
          <h2 className="text-lg font-bold tracking-tight">
            {lang === 'bn' ? 'দৈনিক নামাজের সময়সূচি' : 'Daily Prayer Schedule'}
          </h2>
          <span className="text-xs m3-text-muted">{t.tracker.modifyAnytime}</span>
        </div>

        <div className="divide-y m3-border">
          {WAQT_ORDER.map((waqt) => {
            const isCurrent = current.activeWaqt === waqt;
            const status = getEffectiveStatus(waqt);
            const autoMissed = !todayLog[waqt] && isWaqtEnded(waqt, now, schedule);
            const StatusIcon = status ? STATUS_ICON[status] : Clock3;

            return (
              <motion.div
                key={waqt}
                layout
                transition={M3_SNAPPY}
                className={`flex flex-wrap items-center justify-between gap-4 rounded-2xl px-4 py-4 transition-colors ${
                  isCurrent ? 'my-1' : ''
                }`}
                style={
                  isCurrent
                    ? {
                        backgroundColor: 'var(--m3-primary-container)',
                        color: 'var(--m3-on-primary-container)',
                      }
                    : undefined
                }
              >
                <div className="flex items-center gap-4 min-w-[140px]">
                  <div
                    className="flex h-11 w-11 items-center justify-center rounded-2xl text-sm font-bold shrink-0"
                    style={
                      isCurrent
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : {
                            backgroundColor: 'var(--m3-surface-container-highest)',
                            color: 'var(--m3-on-surface)',
                          }
                    }
                  >
                    {t.waqts[waqt].slice(0, 1)}
                  </div>
                  <div>
                    <p className="text-base font-bold leading-snug">{t.waqts[waqt]}</p>
                    <p className={`text-xs ${isCurrent ? 'opacity-85' : 'm3-text-muted'}`}>
                      {isCurrent
                        ? t.statuses.active
                        : isWaqtEnded(waqt, now, schedule)
                          ? `${t.hero.endsAt} ${formatTime(waqtEnds[waqt], lang)}`
                          : t.statuses.upcoming}
                      {waqt === 'dhuhr' ? ` · ${t.extras.zawal} ${formatTime(schedule.zawalStart, lang)}` : ''}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-4 ml-auto">
                  <span className="font-mono-num text-base font-semibold whitespace-nowrap shrink-0">
                    {formatTime(waqtTimes[waqt], lang)}
                  </span>

                  <button
                    type="button"
                    onClick={() => cycleStatus(waqt)}
                    className="inline-flex min-h-[44px] min-w-[116px] items-center justify-center gap-1.5 rounded-full px-4 py-2 text-xs font-semibold whitespace-nowrap shrink-0 cursor-pointer active:scale-95 transition-transform"
                    style={
                      status === 'in_time'
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : status === 'qaza'
                          ? {
                              backgroundColor: 'var(--m3-tertiary-container)',
                              color: 'var(--m3-on-tertiary-container)',
                            }
                          : status === 'missed'
                            ? {
                                backgroundColor: isCurrent
                                  ? 'rgba(0,0,0,0.14)'
                                  : 'var(--m3-surface-container-highest)',
                                color: isCurrent
                                  ? 'var(--m3-on-primary-container)'
                                  : 'var(--m3-on-surface)',
                              }
                            : {
                                backgroundColor: isCurrent
                                  ? 'rgba(255,255,255,0.45)'
                                  : 'var(--m3-surface-container-high)',
                                color: isCurrent
                                  ? 'var(--m3-on-primary-container)'
                                  : 'var(--m3-on-surface-variant)',
                              }
                    }
                    title={autoMissed ? t.tracker.autoMissedNote : t.tracker.modifyAnytime}
                  >
                    <StatusIcon className="h-3.5 w-3.5 shrink-0" />
                    <span>{status ? t.statuses[status] : t.statuses.unmarked}</span>
                  </button>
                </div>
              </motion.div>
            );
          })}
        </div>
      </section>
    </div>
  );
}
