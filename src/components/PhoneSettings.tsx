import { motion } from 'framer-motion';
import { BellRing, Check, Download, LocateFixed, RefreshCw, Shield, Sparkles, Upload } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { NOTIFICATION_TONES, haptics, playNotificationPreview } from '../lib/audio';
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
import { ContainedLoader, M3_FAST_SPRING, WavyLinearBar } from './ExpressiveShapes';

const RELEASE_REPO = 'mustarikul/tawakkul';
type UpdateState = 'idle' | 'checking' | 'available' | 'downloading' | 'ready' | 'up_to_date' | 'error';

interface PhoneSettingsProps {
  settings: UserSettings;
  t: TranslationPack;
  onUpdate: (patch: Partial<UserSettings>) => void;
  onNotify: (msg: string) => void;
  onPreviewNotification: () => void;
  onExportBackup: () => void;
  onImportBackup: (file: File) => void;
}

export function PhoneSettings({
  settings,
  t,
  onUpdate,
  onNotify,
  onPreviewNotification,
  onExportBackup,
  onImportBackup,
}: PhoneSettingsProps) {
  const lang: LanguageId = settings.language;
  const [cityQuery, setCityQuery] = useState('');
  const [gpsBusy, setGpsBusy] = useState(false);
  const [updateState, setUpdateState] = useState<UpdateState>('idle');
  const [updateTag, setUpdateTag] = useState<string | null>(null);
  const [updateNotes, setUpdateNotes] = useState<string | null>(null);
  const [updateSizeMb, setUpdateSizeMb] = useState<number>(18.4);
  const [downloadPct, setDownloadPct] = useState(0);
  const [updateMessage, setUpdateMessage] = useState<string | null>(null);
  const dlTimerRef = useRef<number | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    return () => {
      if (dlTimerRef.current) window.clearInterval(dlTimerRef.current);
    };
  }, []);

  const isGpsActive = settings.locationMode === 'auto' || settings.selectedCity.id === 'gps';

  const cities = CITY_PRESETS.filter(
    (c) =>
      c.name.toLowerCase().includes(cityQuery.toLowerCase()) ||
      c.country.toLowerCase().includes(cityQuery.toLowerCase())
  );

  const detectGps = () => {
    haptics.press();
    if (!('geolocation' in navigator)) {
      onNotify('GPS unavailable here.');
      return;
    }
    setGpsBusy(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setGpsBusy(false);
        const lat = Number(pos.coords.latitude.toFixed(2));
        const lng = Number(pos.coords.longitude.toFixed(2));
        haptics.confirm();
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
      () => {
        setGpsBusy(false);
        haptics.reject();
        onNotify('Permission denied — choose city below.');
      },
      { enableHighAccuracy: false, maximumAge: 60_000, timeout: 10_000 }
    );
  };

  const checkUpdates = async () => {
    haptics.press();
    setUpdateState('checking');
    setUpdateMessage(lang === 'bn' ? 'নতুন ভার্সন খোঁজা হচ্ছে…' : 'Checking for new releases…');
    try {
      const r = await fetch(`https://api.github.com/repos/${RELEASE_REPO}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (!r.ok) {
        setUpdateState('error');
        setUpdateMessage(r.status === 404 ? 'No releases published yet.' : `GitHub returned ${r.status}.`);
        return;
      }
      const json = (await r.json()) as {
        tag_name?: string;
        body?: string;
        assets?: Array<{ name: string; size?: number }>;
      };
      const tag = json.tag_name || `v${settings.currentVersion}`;
      const apk = json.assets?.find((a) => a.name.toLowerCase().endsWith('.apk'));
      const mb = apk?.size ? Number((apk.size / (1024 * 1024)).toFixed(1)) : 18.4;
      setUpdateTag(tag);
      setUpdateNotes((json.body || '').trim().slice(0, 140) || null);
      setUpdateSizeMb(mb);
      const isNewer = tag.replace(/^v/i, '') !== settings.currentVersion.replace(/^v/i, '');
      if (isNewer) {
        haptics.confirm();
        setUpdateState('available');
        setUpdateMessage(null);
      } else {
        setUpdateState('up_to_date');
        setUpdateMessage(
          lang === 'bn'
            ? `আপনি সর্বশেষ ভার্সনে (${tag}) আছেন`
            : `You're on the latest version (${tag})`
        );
      }
    } catch {
      haptics.reject();
      setUpdateState('error');
      setUpdateMessage(lang === 'bn' ? 'চেক করা যায়নি' : 'Unable to check right now.');
    }
  };

  const startDownloadPreview = () => {
    haptics.press();
    if (dlTimerRef.current) window.clearInterval(dlTimerRef.current);
    setUpdateState('downloading');
    setDownloadPct(0.06);
    setUpdateMessage(null);
    dlTimerRef.current = window.setInterval(() => {
      setDownloadPct((prev) => {
        const next = Math.min(1, prev + 0.14);
        if (next >= 1) {
          if (dlTimerRef.current) window.clearInterval(dlTimerRef.current);
          haptics.confirm();
          setUpdateState('ready');
        }
        return next;
      });
    }, 180);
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
          <div className="min-w-0">
            <p className="text-xs font-bold m3-text-muted">{t.settings.location}</p>
            <p className="text-[11px] font-semibold truncate">
              {isGpsActive
                ? `${lang === 'bn' ? 'স্বয়ংক্রিয় · ' : 'Auto · '}${settings.selectedCity.name}`
                : settings.selectedCity.name}
            </p>
          </div>
          <button
            type="button"
            onClick={detectGps}
            disabled={gpsBusy}
            className="inline-flex h-8 shrink-0 items-center gap-1.5 rounded-full px-3 text-[11px] font-bold cursor-pointer transition-colors disabled:opacity-60"
            style={
              isGpsActive
                ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                : {
                    backgroundColor: 'var(--m3-surface-container-low)',
                    color: 'var(--m3-on-surface)',
                    border: '1px solid color-mix(in srgb, var(--m3-on-surface) 16%, transparent)',
                  }
            }
          >
            <LocateFixed className="h-3.5 w-3.5" />
            <span>{gpsBusy ? '…' : isGpsActive ? t.settings.gpsActive : t.settings.useGps}</span>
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
          {cities.map((c) => {
            const active = !isGpsActive && settings.selectedCity.id === c.id;
            return (
              <button
                key={c.id}
                type="button"
                onClick={() => onUpdate({ locationMode: 'manual', selectedCity: c })}
                className="rounded-full px-3 py-1.5 text-[11px] font-bold cursor-pointer"
                style={
                  active
                    ? { backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }
                    : { backgroundColor: 'var(--m3-surface-container-low)' }
                }
              >
                {c.name}
              </button>
            );
          })}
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

      {/* Optional Waqt-End Reminders */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between gap-3">
          <div className="min-w-0">
            <p className="font-display text-sm font-bold leading-tight">{t.settings.reminders}</p>
            <p
              className="text-[11px] font-medium"
              style={{
                color: settings.reminderEnabled ? 'var(--m3-primary)' : 'var(--m3-on-surface-variant)',
              }}
            >
              {settings.reminderEnabled
                ? lang === 'bn'
                  ? 'সঠিক সময়ে অ্যালার্টের জন্য ব্যাকগ্রাউন্ডে চলছে'
                  : 'Running quietly in background for reliable alerts'
                : lang === 'bn'
                  ? 'ঐচ্ছিক · চালু করলে ব্যাকগ্রাউন্ডে সক্রিয় থাকবে'
                  : 'Optional · enables background reminder service'}
            </p>
          </div>
          <button
            type="button"
            role="switch"
            aria-checked={settings.reminderEnabled}
            onClick={() => {
              const next = !settings.reminderEnabled;
              if (next) haptics.confirm();
              else haptics.tick();
              onUpdate({ reminderEnabled: next });
            }}
            className="relative flex h-7 w-12 shrink-0 items-center rounded-full p-0.5 transition-colors cursor-pointer"
            style={{
              backgroundColor: settings.reminderEnabled
                ? 'var(--m3-primary)'
                : 'var(--m3-surface-container-low)',
            }}
          >
            <motion.span
              layout
              transition={M3_FAST_SPRING}
              className="h-6 w-6 rounded-full shadow-sm"
              style={{
                marginLeft: settings.reminderEnabled ? 'auto' : 0,
                backgroundColor: settings.reminderEnabled
                  ? 'var(--m3-on-primary)'
                  : 'var(--m3-on-surface-variant)',
              }}
            />
          </button>
        </div>

        {settings.reminderEnabled ? (
          <div className="space-y-2.5 pt-1">
            <div className="flex items-center justify-between">
              <p className="text-xs font-bold m3-text-muted">{t.settings.minutesBefore}</p>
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
                    haptics.tick();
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
              onClick={() => {
                haptics.press();
                onPreviewNotification();
              }}
              className="flex h-10 w-full items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer active:scale-95 transition-transform"
            >
              <BellRing className="h-3.5 w-3.5" />
              <span>{t.settings.previewNotification}</span>
            </button>
          </div>
        ) : null}
      </section>

      {/* App Updates (hardcoded repo, M3 Expressive in-app download progress) */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-3">
        <div className="flex items-center justify-between">
          <p className="text-xs font-bold m3-text-muted">{t.settings.updates}</p>
          <span className="font-mono-num text-[11px] font-bold m3-text-muted">
            v{settings.currentVersion}
          </span>
        </div>

        {(updateState === 'available' || updateState === 'downloading' || updateState === 'ready') && updateTag ? (
          <div
            className="rounded-[22px] p-3.5 space-y-2.5"
            style={{
              backgroundColor: 'var(--m3-primary-container)',
              color: 'var(--m3-on-primary-container)',
            }}
          >
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2 min-w-0">
                <span
                  className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full"
                  style={{ backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }}
                >
                  <Sparkles className="h-3.5 w-3.5" />
                </span>
                <div className="min-w-0">
                  <p className="font-display text-xs font-extrabold truncate">
                    {updateTag} {lang === 'bn' ? 'প্রস্তুত' : 'available'}
                  </p>
                  <p className="font-mono-num text-[10px] opacity-80">{updateSizeMb} MB</p>
                </div>
              </div>
              {updateState === 'downloading' ? (
                <span className="font-mono-num text-xs font-extrabold">
                  {Math.round(downloadPct * 100)}%
                </span>
              ) : null}
            </div>

            {updateNotes && updateState === 'available' ? (
              <p className="text-[11px] opacity-85 line-clamp-2">{updateNotes}</p>
            ) : null}

            {updateState === 'downloading' ? (
              <div className="space-y-1">
                <WavyLinearBar progress={downloadPct} height={20} color="var(--m3-primary)" />
                <p className="font-mono-num text-[10px] font-semibold opacity-80">
                  {(downloadPct * updateSizeMb).toFixed(1)} / {updateSizeMb} MB
                </p>
              </div>
            ) : null}
          </div>
        ) : null}

        {updateState === 'up_to_date' && updateMessage ? (
          <div
            className="flex items-center gap-2 rounded-2xl px-3 py-2 text-[11px] font-bold"
            style={{
              backgroundColor: 'var(--status-in-time-container)',
              color: 'var(--status-in-time-on-container)',
            }}
          >
            <Check className="h-3.5 w-3.5 shrink-0" />
            <span>{updateMessage}</span>
          </div>
        ) : null}

        {updateState === 'error' && updateMessage ? (
          <p className="text-[11px] font-semibold" style={{ color: 'var(--status-missed)' }}>
            {updateMessage}
          </p>
        ) : null}

        <div className="flex items-center gap-2">
          {updateState === 'available' ? (
            <button
              type="button"
              onClick={startDownloadPreview}
              className="flex h-10 flex-1 items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer active:scale-95 transition-transform"
            >
              <Download className="h-3.5 w-3.5" />
              <span>{t.settings.downloadUpdate}</span>
            </button>
          ) : updateState === 'ready' ? (
            <button
              type="button"
              onClick={() => {
                haptics.confirm();
                onNotify(`Installer opened for ${updateTag}`);
              }}
              className="flex h-10 flex-1 items-center justify-center gap-2 rounded-full text-xs font-bold cursor-pointer active:scale-95 transition-transform"
              style={{
                backgroundColor: 'var(--status-in-time)',
                color: 'var(--status-in-time-fg)',
              }}
            >
              <Check className="h-3.5 w-3.5" />
              <span>{t.settings.installUpdate}</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={checkUpdates}
              disabled={updateState === 'checking' || updateState === 'downloading'}
              className="flex h-10 flex-1 items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer disabled:opacity-60"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              <span>
                {updateState === 'downloading' ? t.settings.downloading : t.settings.checkUpdates}
              </span>
            </button>
          )}
          {updateState === 'checking' ? <ContainedLoader size={36} /> : null}
        </div>
      </section>

      {/* Data & Backup (Failsafe persistence + Export/Restore JSON) */}
      <section className="rounded-[28px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between">
          <p className="text-xs font-bold m3-text-muted">{t.settings.dataBackup}</p>
          <Shield className="h-4 w-4 m3-text-primary" />
        </div>
        <p className="text-[11px] m3-text-muted">{t.settings.backupNote}</p>
        <input
          ref={fileInputRef}
          type="file"
          accept="application/json,.json"
          className="hidden"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) onImportBackup(file);
            e.target.value = '';
          }}
        />
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => {
              haptics.press();
              onExportBackup();
            }}
            className="flex h-10 items-center justify-center gap-1.5 rounded-full text-xs font-bold m3-primary-container-block cursor-pointer active:scale-95 transition-transform"
          >
            <Download className="h-3.5 w-3.5" />
            <span>{t.settings.exportBackup}</span>
          </button>
          <button
            type="button"
            onClick={() => {
              haptics.press();
              fileInputRef.current?.click();
            }}
            className="flex h-10 items-center justify-center gap-1.5 rounded-full text-xs font-bold m3-tonal-low cursor-pointer active:scale-95 transition-transform"
          >
            <Upload className="h-3.5 w-3.5" />
            <span>{t.settings.restoreBackup}</span>
          </button>
        </div>
      </section>
    </div>
  );
}
