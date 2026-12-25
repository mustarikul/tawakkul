import { motion } from 'framer-motion';
import { CheckCircle2, Clock3, Flame, XCircle } from 'lucide-react';
import { useMemo, useState } from 'react';
import type { TranslationPack } from '../lib/i18n';
import {
  WAQT_ORDER,
  formatDateKey,
  formatNumber,
  isWaqtEnded,
} from '../lib/prayerEngine';
import type {
  DailyPrayerSchedule,
  LanguageId,
  PrayerLog,
  PrayerStatus,
  WaqtId,
} from '../lib/types';
import { M3_SNAPPY } from './ExpressiveMotion';

interface TrackerViewProps {
  now: Date;
  todaySchedule: DailyPrayerSchedule;
  log: PrayerLog;
  lang: LanguageId;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
}

export function TrackerView({
  now,
  todaySchedule,
  log,
  lang,
  t,
  onSetStatus,
}: TrackerViewProps) {
  const [rangeDays, setRangeDays] = useState<7 | 30>(7);

  const daysList = useMemo(() => {
    const out: { date: Date; key: string; isToday: boolean; label: string }[] = [];
    for (let i = rangeDays - 1; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      const key = formatDateKey(d);
      out.push({
        date: d,
        key,
        isToday: i === 0,
        label: `${t.days[d.getDay()].slice(0, 3)} ${formatNumber(d.getDate(), lang)}`,
      });
    }
    return out;
  }, [now, rangeDays, t.days, lang]);

  const stats = useMemo(() => {
    let inTime = 0;
    let qaza = 0;
    let missed = 0;
    let pending = 0;

    daysList.forEach(({ key, isToday }) => {
      const dayLog = log[key] || {};
      WAQT_ORDER.forEach((waqt) => {
        const val = dayLog[waqt];
        if (val === 'in_time') inTime++;
        else if (val === 'qaza') qaza++;
        else if (val === 'missed') missed++;
        else if (isToday && !isWaqtEnded(waqt, now, todaySchedule)) pending++;
        else missed++; // Auto-mark past unmarked waqts as Missed
      });
    });

    const elapsedTotal = Math.max(1, inTime + qaza + missed);
    const inTimePct = Math.round((inTime / elapsedTotal) * 100);

    // Calculate current streak of days with >= 1 prayer logged in_time and 0 missed (or today in progress)
    let streak = 0;
    for (let i = 0; i < 60; i++) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      const key = formatDateKey(d);
      const dayLog = log[key] || {};
      const hasAllDone = WAQT_ORDER.every((w) => {
        if (dayLog[w] === 'in_time' || dayLog[w] === 'qaza') return true;
        if (i === 0 && !isWaqtEnded(w, now, todaySchedule) && !dayLog[w]) return true;
        return false;
      });
      const hasAtLeastOne = WAQT_ORDER.some((w) => dayLog[w] === 'in_time' || dayLog[w] === 'qaza');
      if (hasAllDone && (hasAtLeastOne || i === 0)) {
        if (hasAtLeastOne) streak++;
      } else if (i > 0) {
        break;
      }
    }

    return { inTime, qaza, missed, pending, elapsedTotal, inTimePct, streak };
  }, [daysList, log, now, todaySchedule]);

  const cycleCell = (dateKey: string, waqt: WaqtId, isToday: boolean) => {
    const currentVal = log[dateKey]?.[waqt];
    const effective: PrayerStatus | null = currentVal
      ? currentVal
      : isToday && !isWaqtEnded(waqt, now, todaySchedule)
        ? null
        : 'missed';
    const next: PrayerStatus =
      effective === null
        ? 'in_time'
        : effective === 'in_time'
          ? 'qaza'
          : effective === 'qaza'
            ? 'missed'
            : 'in_time';
    onSetStatus(dateKey, waqt, next);
  };

  return (
    <div className="space-y-6 pb-8">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{t.tracker.title}</h1>
          <p className="mt-1 max-w-2xl text-sm m3-text-muted">{t.tracker.subtitle}</p>
        </div>

        {/* Interactive Range Switch */}
        <div
          className="inline-flex w-fit items-center gap-1 rounded-full p-1"
          style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
        >
          {([7, 30] as const).map((days) => (
            <button
              key={days}
              type="button"
              onClick={() => setRangeDays(days)}
              className="relative min-h-[40px] rounded-full px-5 py-1.5 text-sm font-semibold whitespace-nowrap shrink-0 cursor-pointer"
              style={{
                color: rangeDays === days ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
              }}
            >
              {rangeDays === days ? (
                <motion.span
                  layoutId="tracker-range-bg"
                  transition={M3_SNAPPY}
                  className="absolute inset-0 rounded-full"
                  style={{ backgroundColor: 'var(--m3-primary)' }}
                />
              ) : null}
              <span className="relative z-10">
                {days === 7 ? t.tracker.last7Days : t.tracker.last30Days}
              </span>
            </button>
          ))}
        </div>
      </div>

      {/* KPI Strip */}
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        {[
          {
            label: t.tracker.streak,
            value: `${formatNumber(stats.streak, lang)} ${t.tracker.days}`,
            icon: Flame,
          },
          {
            label: t.tracker.onTimeRate,
            value: `${formatNumber(stats.inTimePct, lang)}%`,
            icon: CheckCircle2,
          },
          {
            label: t.statuses.qaza,
            value: formatNumber(stats.qaza, lang),
            icon: Clock3,
          },
          {
            label: t.statuses.missed,
            value: formatNumber(stats.missed, lang),
            icon: XCircle,
          },
        ].map((metric) => {
          const Icon = metric.icon;
          return (
            <div key={metric.label} className="rounded-[1.75rem] p-5 m3-card flex flex-col justify-between">
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-medium m3-text-muted">{metric.label}</span>
                <Icon className="h-4 w-4 m3-text-primary shrink-0" />
              </div>
              <p className="mt-3 font-mono-num text-2xl font-semibold sm:text-3xl">{metric.value}</p>
            </div>
          );
        })}
      </div>

      {/* Stacked Distribution Bar */}
      <section className="rounded-[2rem] p-6 m3-card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-bold">
            {lang === 'bn' ? 'অগ্রগতির বিশ্লেষণ' : 'Status Distribution'}
          </h2>
          <div className="flex flex-wrap items-center gap-4 text-xs m3-text-muted">
            <span>
              {t.statuses.in_time}: {formatNumber(stats.inTime, lang)}
            </span>
            <span>·</span>
            <span>
              {t.statuses.qaza}: {formatNumber(stats.qaza, lang)}
            </span>
            <span>·</span>
            <span>
              {t.statuses.missed}: {formatNumber(stats.missed, lang)}
            </span>
          </div>
        </div>
        <div
          className="flex h-5 w-full overflow-hidden rounded-full gap-1"
          style={{ backgroundColor: 'var(--m3-surface-container-highest)' }}
        >
          <motion.div
            layout
            transition={M3_SNAPPY}
            style={{
              width: `${(stats.inTime / stats.elapsedTotal) * 100}%`,
              backgroundColor: 'var(--m3-primary)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            transition={M3_SNAPPY}
            style={{
              width: `${(stats.qaza / stats.elapsedTotal) * 100}%`,
              backgroundColor: 'var(--m3-tertiary)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            transition={M3_SNAPPY}
            style={{
              width: `${(stats.missed / stats.elapsedTotal) * 100}%`,
              backgroundColor: 'color-mix(in srgb, var(--m3-on-surface) 22%, transparent)',
            }}
            className="h-full rounded-full"
          />
        </div>
        <p className="text-xs m3-text-muted">{t.tracker.autoMissedNote}</p>
      </section>

      {/* Editable Prayer Matrix */}
      <section className="rounded-[2rem] p-4 sm:p-6 m3-card overflow-x-auto">
        <div className="min-w-[540px]">
          <div className="grid grid-cols-[120px_repeat(5,1fr)] gap-2 pb-3 px-2 text-xs font-semibold m3-text-muted">
            <span>{lang === 'bn' ? 'তারিখ' : 'Date'}</span>
            {WAQT_ORDER.map((w) => (
              <span key={w} className="text-center">
                {t.waqts[w]}
              </span>
            ))}
          </div>

          <div className="divide-y m3-border">
            {[...daysList].reverse().map(({ key, isToday, label }) => {
              const dayLog = log[key] || {};
              return (
                <div
                  key={key}
                  className="grid grid-cols-[120px_repeat(5,1fr)] items-center gap-2 py-2.5 px-2"
                >
                  <span className={`text-sm ${isToday ? 'font-bold m3-text-primary' : 'm3-text-muted'}`}>
                    {label}
                  </span>
                  {WAQT_ORDER.map((waqt) => {
                    const explicit = dayLog[waqt];
                    const effective: PrayerStatus | null = explicit
                      ? explicit
                      : isToday && !isWaqtEnded(waqt, now, todaySchedule)
                        ? null
                        : 'missed';

                    return (
                      <motion.button
                        key={waqt}
                        type="button"
                        whileTap={{ scale: 0.92 }}
                        onClick={() => cycleCell(key, waqt, isToday)}
                        className="flex min-h-[42px] w-full items-center justify-center rounded-2xl text-xs font-semibold cursor-pointer transition-colors"
                        style={
                          effective === 'in_time'
                            ? {
                                backgroundColor: 'var(--m3-primary)',
                                color: 'var(--m3-on-primary)',
                              }
                            : effective === 'qaza'
                              ? {
                                  backgroundColor: 'var(--m3-tertiary-container)',
                                  color: 'var(--m3-on-tertiary-container)',
                                }
                              : effective === 'missed'
                                ? {
                                    backgroundColor: 'var(--m3-surface-container-highest)',
                                    color: 'var(--m3-on-surface-variant)',
                                  }
                                : {
                                    backgroundColor: 'var(--m3-surface-container)',
                                    color: 'var(--m3-on-surface-variant)',
                                    border: '1px dashed var(--m3-outline-variant)',
                                  }
                        }
                      >
                        {effective ? t.statuses[effective] : '—'}
                      </motion.button>
                    );
                  })}
                </div>
              );
            })}
          </div>
        </div>
      </section>
    </div>
  );
}
