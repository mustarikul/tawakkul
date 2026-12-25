import { motion } from 'framer-motion';
import { Flame } from 'lucide-react';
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
import { M3_FAST_SPRING, buildScallopPath } from './ExpressiveShapes';

interface PhoneTrackerProps {
  now: Date;
  schedule: DailyPrayerSchedule;
  log: PrayerLog;
  lang: LanguageId;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
}

export function PhoneTracker({
  now,
  schedule,
  log,
  lang,
  t,
  onSetStatus,
}: PhoneTrackerProps) {
  const [days, setDays] = useState<7 | 30>(7);

  const dayList = useMemo(() => {
    const arr: { key: string; label: string; isToday: boolean }[] = [];
    for (let i = days - 1; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      arr.push({
        key: formatDateKey(d),
        label: `${t.days[d.getDay()].slice(0, 2)} ${formatNumber(d.getDate(), lang)}`,
        isToday: i === 0,
      });
    }
    return arr;
  }, [days, now, t.days, lang]);

  const stats = useMemo(() => {
    let inTime = 0;
    let qaza = 0;
    let missed = 0;
    dayList.forEach(({ key, isToday }) => {
      const row = log[key] || {};
      WAQT_ORDER.forEach((w) => {
        const v = row[w];
        if (v === 'in_time') inTime++;
        else if (v === 'qaza') qaza++;
        else if (v === 'missed') missed++;
        else if (!(isToday && !isWaqtEnded(w, now, schedule))) missed++;
      });
    });
    const total = Math.max(1, inTime + qaza + missed);
    const rate = Math.round((inTime / total) * 100);

    let streak = 0;
    for (let i = 0; i < 60; i++) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      const row = log[formatDateKey(d)] || {};
      const ok = WAQT_ORDER.every((w) => row[w] === 'in_time' || row[w] === 'qaza');
      if (ok) streak++;
      else if (i > 0) break;
    }

    return { inTime, qaza, missed, total, rate, streak };
  }, [dayList, log, now, schedule]);

  const scallop = useMemo(() => buildScallopPath(50, 50, 47, 40, 9), []);

  const cycle = (dateKey: string, waqt: WaqtId, isToday: boolean) => {
    const explicit = log[dateKey]?.[waqt];
    const effective = explicit ?? (isToday && !isWaqtEnded(waqt, now, schedule) ? null : 'missed');
    const next: PrayerStatus =
      effective === null ? 'in_time' : effective === 'in_time' ? 'qaza' : effective === 'qaza' ? 'missed' : 'in_time';
    onSetStatus(dateKey, waqt, next);
  };

  return (
    <div className="space-y-4 pb-6">
      <div className="flex items-center justify-between gap-2 pt-1">
        <h1 className="font-display text-2xl font-extrabold">{t.tracker.title}</h1>
        <div className="inline-flex rounded-full p-1 m3-tonal-high">
          {([7, 30] as const).map((d) => (
            <button
              key={d}
              type="button"
              onClick={() => setDays(d)}
              className="relative h-8 rounded-full px-3 text-[11px] font-bold cursor-pointer whitespace-nowrap"
              style={{
                color: days === d ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
              }}
            >
              {days === d ? (
                <motion.span
                  layoutId="phone-tracker-range"
                  transition={M3_FAST_SPRING}
                  className="absolute inset-0 rounded-full"
                  style={{ backgroundColor: 'var(--m3-primary)' }}
                />
              ) : null}
              <span className="relative z-10">
                {d === 7 ? t.tracker.last7Days : t.tracker.last30Days}
              </span>
            </button>
          ))}
        </div>
      </div>

      {/* Expressive Scalloped Streak + Green On-Time Completion Ring */}
      <div className="grid grid-cols-2 gap-3">
        <div className="rounded-[32px] p-4 m3-primary-container-block flex flex-col items-center justify-center text-center">
          <div className="relative flex h-20 w-20 items-center justify-center">
            <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full m3-spin-slow">
              <path d={scallop} fill="var(--m3-primary)" />
            </svg>
            <div className="relative z-10 flex flex-col items-center" style={{ color: 'var(--m3-on-primary)' }}>
              <Flame className="h-4 w-4" />
              <span className="font-display text-xl font-extrabold leading-none">
                {formatNumber(stats.streak, lang)}
              </span>
            </div>
          </div>
          <p className="mt-2 text-[11px] font-bold opacity-85">
            {t.tracker.streak} ({t.tracker.days})
          </p>
        </div>

        <div
          className="rounded-[32px] p-4 flex flex-col items-center justify-center text-center"
          style={{
            backgroundColor: 'var(--status-in-time-container)',
            color: 'var(--status-in-time-on-container)',
          }}
        >
          <div className="relative flex h-20 w-20 items-center justify-center">
            <svg viewBox="0 0 100 100" className="h-full w-full -rotate-90">
              <circle
                cx="50"
                cy="50"
                r="40"
                fill="none"
                stroke="currentColor"
                strokeOpacity="0.16"
                strokeWidth="9"
              />
              <motion.circle
                cx="50"
                cy="50"
                r="40"
                fill="none"
                stroke="var(--status-in-time)"
                strokeWidth="9"
                strokeLinecap="round"
                strokeDasharray={251.2}
                animate={{ strokeDashoffset: 251.2 * (1 - stats.rate / 100) }}
                transition={M3_FAST_SPRING}
              />
            </svg>
            <span className="absolute font-display text-lg font-extrabold tabular-nums">
              {formatNumber(stats.rate, lang)}%
            </span>
          </div>
          <p className="mt-2 text-[11px] font-bold opacity-90">{t.tracker.onTimeRate}</p>
        </div>
      </div>

      {/* Green / Yellow / Red Stacked Distribution Bar */}
      <div className="rounded-[26px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between text-[11px] font-bold">
          <span style={{ color: 'var(--status-in-time)' }}>
            {t.statuses.in_time} {formatNumber(stats.inTime, lang)}
          </span>
          <span style={{ color: 'var(--status-qaza)' }}>
            {t.statuses.qaza} {formatNumber(stats.qaza, lang)}
          </span>
          <span style={{ color: 'var(--status-missed)' }}>
            {t.statuses.missed} {formatNumber(stats.missed, lang)}
          </span>
        </div>
        <div className="flex h-3.5 w-full gap-1 overflow-hidden rounded-full bg-black/10 dark:bg-white/10">
          <motion.div
            layout
            style={{
              width: `${(stats.inTime / stats.total) * 100}%`,
              backgroundColor: 'var(--status-in-time)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            style={{
              width: `${(stats.qaza / stats.total) * 100}%`,
              backgroundColor: 'var(--status-qaza)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            style={{
              width: `${(stats.missed / stats.total) * 100}%`,
              backgroundColor: 'var(--status-missed)',
            }}
            className="h-full rounded-full"
          />
        </div>
        <p className="text-[11px] m3-text-muted">{t.tracker.autoMissedNote}</p>
      </div>

      {/* Editable Green / Yellow / Red Matrix */}
      <div className="rounded-[28px] p-3.5 m3-tonal-low space-y-1.5">
        <div className="grid grid-cols-[54px_repeat(5,1fr)] gap-1 text-[10px] font-bold m3-text-muted text-center pb-1">
          <span className="text-left pl-1">{lang === 'bn' ? 'দিন' : 'Day'}</span>
          {WAQT_ORDER.map((w) => (
            <span key={w}>{t.waqts[w].slice(0, 3)}</span>
          ))}
        </div>

        {[...dayList].reverse().slice(0, days === 7 ? 7 : 14).map(({ key, label, isToday }) => {
          const row = log[key] || {};
          return (
            <div key={key} className="grid grid-cols-[54px_repeat(5,1fr)] items-center gap-1.5">
              <span className={`text-[11px] pl-1 ${isToday ? 'font-bold m3-text-primary' : 'm3-text-muted'}`}>
                {label}
              </span>
              {WAQT_ORDER.map((w) => {
                const exp = row[w];
                const eff = exp ?? (isToday && !isWaqtEnded(w, now, schedule) ? null : 'missed');
                return (
                  <motion.button
                    key={w}
                    type="button"
                    whileTap={{ scale: 0.85 }}
                    onClick={() => cycle(key, w, isToday)}
                    aria-label={`${label} ${t.waqts[w]}`}
                    className="h-9 w-full flex items-center justify-center text-[11px] font-extrabold cursor-pointer"
                    style={{
                      borderRadius: eff === 'in_time' ? '999px' : eff === 'qaza' ? '12px' : '7px',
                      backgroundColor:
                        eff === 'in_time'
                          ? 'var(--status-in-time)'
                          : eff === 'qaza'
                            ? 'var(--status-qaza)'
                            : eff === 'missed'
                              ? 'var(--status-missed)'
                              : 'var(--m3-surface-container)',
                      color:
                        eff === 'in_time'
                          ? 'var(--status-in-time-fg)'
                          : eff === 'qaza'
                            ? 'var(--status-qaza-fg)'
                            : eff === 'missed'
                              ? 'var(--status-missed-fg)'
                              : 'var(--m3-on-surface-variant)',
                    }}
                  >
                    {eff === 'in_time' ? '✓' : eff === 'qaza' ? 'Q' : eff === 'missed' ? '×' : '·'}
                  </motion.button>
                );
              })}
            </div>
          );
        })}
      </div>
    </div>
  );
}
