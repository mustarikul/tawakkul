import { motion } from 'framer-motion';
import { BellRing, Check, ExternalLink, LocateFixed, RefreshCw } from 'lucide-react';
import { useState } from 'react';
import { NOTIFICATION_TONES, playNotificationPreview } from '../lib/audio';
import type { TranslationPack } from '../lib/i18n';
import { CALCULATION_METHODS, CITY_PRESETS, formatNumber } from '../lib/prayerEngine';
import { CUSTOM_PALETTES, PRAYER_PHASE_PALETTES } from '../lib/themes';
import type {
  CalculationMethodId,
  ColorSource,
  CustomPaletteId,
  FontSizeId,
  LanguageId,
  MadhabId,
  NotificationToneId,
  ReminderAlertMode,
  ThemeMode,
  UserSettings,
} from '../lib/types';
import { ContainedLoader, M3_FAST_SPRING } from './ExpressiveShapes';

interface PhoneSettingsProps {
  settings: UserSettings;
  t: TranslationPack;
  onUpdate: (patch: Partial<UserSettings>) => void;
  onNotify: (msg: string) => void;
  onPreviewNotification: () => void;
}

export function PhoneSettings({
  settings,
  t,
  onUpdate,
  onNotify,
  onPreviewNotification,
}: PhoneSettingsProps) {
  const lang: LanguageId = settings.language;
  const [cityQuery, setCityQuery] = useState('');
  const [checking, setChecking] = useState(false);
  const [releaseInfo, setReleaseInfo] = useState<{ msg: string; url?: string } | null>(null);

  const cities = CITY_PRESETS.filter(
    (c) =>
      c.name.toLowerCase().includes(cityQuery.toLowerCase()) ||
      c.country.toLowerCase().includes(cityQuery.toLowerCase())
  );

  const detectGps = () => {
    if (!('geolocation' in navigator)) {
      onNotify('GPS unavailable here.');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = Number(pos.coords.latitude.toFixed(4));
        const lng = Number(pos.coords.longitude.toFixed(4));
        onUpdate({
          locationMode: 'auto',
          selectedCity: {
            id: 'gps',
            name: `${lat}, ${lng}`,
            country: 'GPS',
            lat,
            lng,
            tzOffset: -new Date().getTimezoneOffset() / 60,
          },
        });
        onNotify(`GPS set: ${lat}, ${lng}`);
      },
      () => onNotify('Permission denied — choose city below.')
    );
  };

  const checkUpdates = async () => {
    const repo = settings.githubRepo.trim();
    if (!repo.includes('/')) {
      setReleaseInfo({ msg: 'Set repo as owner/repo first.' });
      return;
    }
    setChecking(true);
    setReleaseInfo(null);
    try {
      const r = await fetch(`https://api.github.com/repos/${repo}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (!r.ok) {
        setReleaseInfo({
          msg: r.status === 404 ? 'No releases published yet.' : `GitHub returned ${r.status}.`,
        });
        return;
      }
      const json = (await r.json()) as {
        tag_name?: string;
        html_url?: string;
        assets?: Array<{ name: string; browser_download_url: string }>;
      };
      const tag = json.tag_name || 'v1.0.0';
      const apk = json.assets?.find((a) => a.name.toLowerCase().endsWith('.apk'));
      setReleaseInfo({
        msg:
          tag.replace(/^v/, '') !== settings.currentVersion.replace(/^v/, '')
            ? `${t.settings.updateAvailable} (${tag})`
            : `${t.settings.upToDate} (${tag})`,
        url: apk?.browser_download_url || json.html_url,
      });
    } catch {
      setReleaseInfo({ msg: 'Unable to reach GitHub API.' });
    } finally {
      setChecking(false);
    }
  };

  return (
    <div className="space-y-3.5 pb-6">
      <h1 className="font-display text-2xl font-extrabold pt-1">{t.settings.title}</h1>

      {/* Color & Theme Block */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-3">
        <p className="text-xs font-bold m3-text-muted">{t.settings.themeMode}</p>
        <div className="grid grid-cols-3 gap-1 rounded-full p-1 m3-tonal-low">
          {(['system', 'light', 'dark'] as ThemeMode[]).map((m) => (
            <button
              key={m}
              type="button"
              onClick={() => onUpdate({ themeMode: m })}
              className="relative h-9 rounded-full text-xs font-bold cursor-pointer"
              style={{
                color: settings.themeMode === m ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
              }}
            >
              {settings.themeMode === m ? (
                <motion.span
                  layoutId="ps-theme-pill"
                  transition={M3_FAST_SPRING}
                  className="absolute inset-0 rounded-full"
                  style={{ backgroundColor: 'var(--m3-primary)' }}
                />
              ) : null}
              <span className="relative z-10">{t.settings[m]}</span>
            </button>
          ))}
        </div>

        <p className="text-xs font-bold m3-text-muted pt-1">{t.settings.colorSource}</p>
        <div className="grid grid-cols-3 gap-1 rounded-full p-1 m3-tonal-low">
          {([
            { id: 'system' as ColorSource, label: t.settings.system },
            { id: 'prayer_time' as ColorSource, label: t.settings.prayerTimeColor },
            { id: 'custom' as ColorSource, label: t.settings.customColor },
          ]).map((o) => (
            <button
              key={o.id}
              type="button"
              onClick={() => onUpdate({ colorSource: o.id })}
              className="relative h-9 rounded-full px-1 text-xs font-bold truncate cursor-pointer"
              style={{
                color: settings.colorSource === o.id ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
              }}
            >
              {settings.colorSource === o.id ? (
                <motion.span
                  layoutId="ps-color-pill"
                  transition={M3_FAST_SPRING}
                  className="absolute inset-0 rounded-full"
                  style={{ backgroundColor: 'var(--m3-primary)' }}
                />
              ) : null}
              <span className="relative z-10">{o.label}</span>
            </button>
          ))}
        </div>

        {settings.colorSource === 'prayer_time' ? (
          <div className="flex flex-wrap gap-1.5 pt-1">
            {Object.values(PRAYER_PHASE_PALETTES).map((p) => (
              <span
                key={p.id}
                className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[10px] font-bold m3-tonal-low"
              >
                <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: p.swatch }} />
                {p.label.split(' ')[0]}
              </span>
            ))}
          </div>
        ) : null}

        {settings.colorSource === 'custom' ? (
          <div className="grid grid-cols-3 gap-2 pt-1">
            {(Object.keys(CUSTOM_PALETTES) as CustomPaletteId[]).map((id) => {
              const p = CUSTOM_PALETTES[id];
              const active = settings.customPalette === id;
              return (
                <motion.button
                  key={id}
                  type="button"
                  whileTap={{ scale: 0.92 }}
                  onClick={() => onUpdate({ customPalette: id })}
                  className="flex flex-col items-center gap-1 rounded-[18px] py-2.5 px-1 text-[10px] font-bold cursor-pointer"
                  style={
                    active
                      ? { backgroundColor: 'var(--m3-primary-container)', color: 'var(--m3-on-primary-container)' }
                      : { backgroundColor: 'var(--m3-surface-container-low)' }
                  }
                >
                  <span
                    className="flex h-7 w-7 items-center justify-center rounded-full"
                    style={{ backgroundColor: p.swatch }}
                  >
                    {active ? <Check className="h-3.5 w-3.5 text-white" /> : null}
                  </span>
                  <span className="truncate max-w-full">{p.label.split(' ')[0]}</span>
                </motion.button>
              );
            })}
          </div>
        ) : null}
      </section>

      {/* Language & Font Size */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-3">
        <div className="grid grid-cols-2 gap-1 rounded-full p-1 m3-tonal-low">
          {([
            { id: 'en' as LanguageId, label: 'English' },
            { id: 'bn' as LanguageId, label: 'বাংলা' },
          ]).map((l) => (
            <button
              key={l.id}
              type="button"
              onClick={() => onUpdate({ language: l.id })}
              className="h-9 rounded-full text-xs font-bold cursor-pointer"
              style={
                settings.language === l.id
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : undefined
              }
            >
              {l.label}
            </button>
          ))}
        </div>

        <div className="grid grid-cols-3 gap-1 rounded-full p-1 m3-tonal-low">
          {(['small', 'standard', 'large'] as FontSizeId[]).map((sz) => (
            <button
              key={sz}
              type="button"
              onClick={() => onUpdate({ fontSize: sz })}
              className="h-9 rounded-full text-xs font-bold cursor-pointer"
              style={
                settings.fontSize === sz
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : undefined
              }
            >
              {t.settings[sz]}
            </button>
          ))}
        </div>
      </section>

      {/* Location, Method & Madhab */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between gap-2">
          <p className="text-xs font-bold m3-text-muted">{t.settings.location}</p>
          <button
            type="button"
            onClick={detectGps}
            className="inline-flex h-8 items-center gap-1 rounded-full px-3 text-[11px] font-bold m3-primary-block cursor-pointer"
          >
            <LocateFixed className="h-3 w-3" />
            <span>GPS</span>
          </button>
        </div>
        <input
          type="text"
          value={cityQuery}
          onChange={(e) => setCityQuery(e.target.value)}
          placeholder={t.settings.manualLocation}
          className="h-10 w-full rounded-2xl px-3.5 text-xs outline-none m3-tonal-low"
        />
        <div className="flex flex-wrap gap-1.5 max-h-24 overflow-y-auto no-scrollbar">
          {cities.map((c) => (
            <button
              key={c.id}
              type="button"
              onClick={() => onUpdate({ locationMode: 'manual', selectedCity: c })}
              className="rounded-full px-3 py-1.5 text-[11px] font-bold cursor-pointer"
              style={
                settings.selectedCity.id === c.id
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : { backgroundColor: 'var(--m3-surface-container-low)' }
              }
            >
              {c.name}
            </button>
          ))}
        </div>

        <select
          value={settings.calculationMethod}
          onChange={(e) => onUpdate({ calculationMethod: e.target.value as CalculationMethodId })}
          className="h-10 w-full rounded-2xl px-3 text-xs font-semibold outline-none m3-tonal-low cursor-pointer"
        >
          {CALCULATION_METHODS.map((m) => (
            <option key={m.id} value={m.id}>
              {m.label}
            </option>
          ))}
        </select>

        <div className="grid grid-cols-2 gap-1.5">
          {([
            { id: 'shafi' as MadhabId, label: "Shafi'i (1×)" },
            { id: 'hanafi' as MadhabId, label: 'Hanafi (2×)' },
          ]).map((m) => (
            <button
              key={m.id}
              type="button"
              onClick={() => onUpdate({ madhab: m.id })}
              className="h-9 rounded-full text-xs font-bold cursor-pointer"
              style={
                settings.madhab === m.id
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : { backgroundColor: 'var(--m3-surface-container-low)' }
              }
            >
              {m.label}
            </button>
          ))}
        </div>
      </section>

      {/* Reminders & Notification Tone Preview */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between">
          <p className="text-xs font-bold m3-text-muted">{t.settings.reminders}</p>
          <span className="font-mono-num text-[11px] font-bold">
            {formatNumber(settings.reminderMinutesBefore, lang)}m
          </span>
        </div>
        <div className="grid grid-cols-5 gap-1">
          {[5, 10, 15, 20, 30].map((m) => (
            <button
              key={m}
              type="button"
              onClick={() => onUpdate({ reminderMinutesBefore: m })}
              className="h-9 rounded-2xl text-[11px] font-bold font-mono-num cursor-pointer"
              style={
                settings.reminderMinutesBefore === m
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : { backgroundColor: 'var(--m3-surface-container-low)' }
              }
            >
              {formatNumber(m, lang)}
            </button>
          ))}
        </div>

        <div className="grid grid-cols-3 gap-1 rounded-full p-1 m3-tonal-low">
          {(['sound', 'vibrate', 'silent'] as ReminderAlertMode[]).map((mode) => (
            <button
              key={mode}
              type="button"
              onClick={() => onUpdate({ reminderMode: mode })}
              className="h-8 rounded-full text-[11px] font-bold cursor-pointer"
              style={
                settings.reminderMode === mode
                  ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                  : undefined
              }
            >
              {t.settings[mode]}
            </button>
          ))}
        </div>

        {/* Notification Tone Picker */}
        <div className="grid grid-cols-2 gap-1.5">
          {NOTIFICATION_TONES.map((tone) => (
            <button
              key={tone.id}
              type="button"
              onClick={() => {
                onUpdate({ notificationTone: tone.id as NotificationToneId });
                playNotificationPreview(
                  'sound',
                  tone.id as NotificationToneId,
                  false,
                  'normal'
                );
              }}
              className="h-9 rounded-2xl text-[11px] font-bold cursor-pointer"
              style={
                settings.notificationTone === tone.id
                  ? {
                      backgroundColor: 'var(--m3-primary-container)',
                      color: 'var(--m3-on-primary-container)',
                    }
                  : { backgroundColor: 'var(--m3-surface-container-low)' }
              }
            >
              {tone.label}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={onPreviewNotification}
          className="flex h-10 w-full items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer active:scale-95 transition-transform"
        >
          <BellRing className="h-3.5 w-3.5" />
          <span>{t.settings.previewNotification}</span>
        </button>
      </section>

      {/* GitHub Releases Updater */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between">
          <p className="text-xs font-bold m3-text-muted">{t.settings.updates}</p>
          <span className="font-mono-num text-[11px] m3-text-muted">v{settings.currentVersion}</span>
        </div>
        <input
          type="text"
          value={settings.githubRepo}
          onChange={(e) => onUpdate({ githubRepo: e.target.value })}
          placeholder="owner/tawakkul"
          className="h-10 w-full rounded-2xl px-3.5 font-mono-num text-xs outline-none m3-tonal-low"
        />
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={checkUpdates}
            disabled={checking}
            className="flex h-10 flex-1 items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer disabled:opacity-60"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            <span>{t.settings.checkUpdates}</span>
          </button>
          {checking ? <ContainedLoader size={36} /> : null}
        </div>
        {releaseInfo ? (
          <div className="flex items-center justify-between gap-2 text-[11px] pt-1">
            <span className="truncate">{releaseInfo.msg}</span>
            {releaseInfo.url ? (
              <a
                href={releaseInfo.url}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 font-bold m3-text-primary shrink-0"
              >
                APK <ExternalLink className="h-3 w-3" />
              </a>
            ) : null}
          </div>
        ) : null}
      </section>
    </div>
  );
}
