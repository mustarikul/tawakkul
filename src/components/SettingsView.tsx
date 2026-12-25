import { motion } from 'framer-motion';
import {
  BellRing,
  Check,
  ExternalLink,
  GitBranch,
  KeyRound,
  LocateFixed,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import { useState } from 'react';
import { playTakbirPreview } from '../lib/audio';
import type { TranslationPack } from '../lib/i18n';
import { CALCULATION_METHODS, CITY_PRESETS, formatNumber } from '../lib/prayerEngine';
import { CUSTOM_PALETTES, PRAYER_PHASE_PALETTES } from '../lib/themes';
import type {
  CalculationMethodId,
  CityPreset,
  ColorSource,
  CustomPaletteId,
  FontSizeId,
  LanguageId,
  MadhabId,
  ReminderAlertMode,
  ThemeMode,
  UserSettings,
} from '../lib/types';
import { ContainedLoadingIndicator, M3_SNAPPY } from './ExpressiveMotion';

interface SettingsViewProps {
  settings: UserSettings;
  t: TranslationPack;
  onUpdate: (patch: Partial<UserSettings>) => void;
}

interface ReleaseCheckState {
  status: 'idle' | 'loading' | 'up_to_date' | 'update_available' | 'error';
  latestTag?: string;
  apkUrl?: string;
  message?: string;
}

export function SettingsView({ settings, t, onUpdate }: SettingsViewProps) {
  const lang: LanguageId = settings.language;
  const [citySearch, setCitySearch] = useState('');
  const [gpsStatus, setGpsStatus] = useState<string | null>(null);
  const [audioFeedback, setAudioFeedback] = useState<string | null>(null);
  const [releaseState, setReleaseState] = useState<ReleaseCheckState>({ status: 'idle' });

  const filteredCities = CITY_PRESETS.filter(
    (c) =>
      c.name.toLowerCase().includes(citySearch.toLowerCase()) ||
      c.country.toLowerCase().includes(citySearch.toLowerCase())
  );

  const handleDetectGps = () => {
    if (!('geolocation' in navigator)) {
      setGpsStatus('Geolocation unavailable on this device.');
      return;
    }
    setGpsStatus('Locating...');
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = Number(pos.coords.latitude.toFixed(4));
        const lng = Number(pos.coords.longitude.toFixed(4));
        const tzOffset = -new Date().getTimezoneOffset() / 60;
        const customCity: CityPreset = {
          id: 'gps',
          name: `GPS (${lat}, ${lng})`,
          country: 'Current Location',
          lat,
          lng,
          tzOffset,
        };
        onUpdate({ locationMode: 'auto', selectedCity: customCity });
        setGpsStatus(`Updated via GPS: ${lat}, ${lng}`);
      },
      () => {
        setGpsStatus('Location permission denied — choose a city manually below.');
      },
      { timeout: 8000 }
    );
  };

  const handleTestReminder = () => {
    const res = playTakbirPreview(
      settings.reminderMode,
      settings.respectRingerState,
      settings.simulateRinger
    );
    setAudioFeedback(res.note);
  };

  const handleCheckUpdates = async () => {
    const repo = settings.githubRepo.trim();
    if (!repo || !repo.includes('/')) {
      setReleaseState({
        status: 'error',
        message: 'Enter your GitHub repository as owner/repo (e.g. username/tawakkul).',
      });
      return;
    }

    setReleaseState({ status: 'loading' });
    try {
      const resp = await fetch(`https://api.github.com/repos/${repo}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (!resp.ok) {
        setReleaseState({
          status: 'error',
          message:
            resp.status === 404
              ? 'No published GitHub release found yet. Push to main to trigger the signed APK release workflow.'
              : `GitHub API returned status ${resp.status}.`,
        });
        return;
      }
      const data = (await resp.json()) as {
        tag_name?: string;
        html_url?: string;
        assets?: Array<{ name: string; browser_download_url: string }>;
      };
      const tag = data.tag_name || 'v1.0.0';
      const apkAsset = data.assets?.find((a) => a.name.toLowerCase().endsWith('.apk'));
      const currentClean = settings.currentVersion.replace(/^v/, '');
      const latestClean = tag.replace(/^v/, '');

      if (latestClean !== currentClean) {
        setReleaseState({
          status: 'update_available',
          latestTag: tag,
          apkUrl: apkAsset?.browser_download_url || data.html_url,
          message: `${t.settings.updateAvailable} (${tag})`,
        });
      } else {
        setReleaseState({
          status: 'up_to_date',
          latestTag: tag,
          message: `${t.settings.upToDate} (${tag})`,
        });
      }
    } catch {
      setReleaseState({
        status: 'error',
        message: 'Could not reach GitHub Releases API right now.',
      });
    }
  };

  return (
    <div className="space-y-6 pb-10">
      <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{t.settings.title}</h1>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2 items-start">
        {/* Appearance & Material 3 Expressive Color */}
        <section className="rounded-[2rem] p-6 m3-card space-y-6">
          <h2 className="text-base font-bold">{t.settings.appearance}</h2>

          {/* Theme Mode */}
          <div className="space-y-2.5">
            <p className="text-xs font-semibold m3-text-muted">{t.settings.themeMode}</p>
            <div
              className="grid grid-cols-3 gap-1 rounded-full p-1"
              style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
            >
              {(['system', 'light', 'dark'] as ThemeMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdate({ themeMode: mode })}
                  className="relative min-h-[42px] rounded-full text-sm font-semibold cursor-pointer whitespace-nowrap"
                  style={{
                    color: settings.themeMode === mode ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
                  }}
                >
                  {settings.themeMode === mode ? (
                    <motion.span
                      layoutId="settings-theme-mode"
                      transition={M3_SNAPPY}
                      className="absolute inset-0 rounded-full"
                      style={{ backgroundColor: 'var(--m3-primary)' }}
                    />
                  ) : null}
                  <span className="relative z-10">{t.settings[mode]}</span>
                </button>
              ))}
            </div>
          </div>

          {/* Color Source */}
          <div className="space-y-2.5">
            <p className="text-xs font-semibold m3-text-muted">{t.settings.colorSource}</p>
            <div
              className="grid grid-cols-3 gap-1 rounded-full p-1"
              style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
            >
              {([
                { id: 'system' as ColorSource, label: t.settings.system },
                { id: 'prayer_time' as ColorSource, label: t.settings.prayerTimeColor },
                { id: 'custom' as ColorSource, label: t.settings.customColor },
              ]).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => onUpdate({ colorSource: opt.id })}
                  className="relative min-h-[42px] rounded-full px-2 text-xs sm:text-sm font-semibold cursor-pointer whitespace-nowrap truncate"
                  style={{
                    color: settings.colorSource === opt.id ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
                  }}
                >
                  {settings.colorSource === opt.id ? (
                    <motion.span
                      layoutId="settings-color-src"
                      transition={M3_SNAPPY}
                      className="absolute inset-0 rounded-full"
                      style={{ backgroundColor: 'var(--m3-primary)' }}
                    />
                  ) : null}
                  <span className="relative z-10">{opt.label}</span>
                </button>
              ))}
            </div>

            {/* Preview swatches under Time of Prayer */}
            {settings.colorSource === 'prayer_time' ? (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 pt-2">
                {Object.values(PRAYER_PHASE_PALETTES).map((p) => (
                  <div
                    key={p.id}
                    className="flex items-center gap-2 rounded-2xl px-3 py-2 text-xs"
                    style={{ backgroundColor: 'var(--m3-surface-container)' }}
                  >
                    <span
                      className="h-3.5 w-3.5 rounded-full shrink-0"
                      style={{ backgroundColor: p.swatch }}
                    />
                    <span className="truncate">{p.label}</span>
                  </div>
                ))}
              </div>
            ) : null}

            {/* Custom Palette Picker */}
            {settings.colorSource === 'custom' ? (
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5 pt-2">
                {(Object.keys(CUSTOM_PALETTES) as CustomPaletteId[]).map((id) => {
                  const p = CUSTOM_PALETTES[id];
                  const active = settings.customPalette === id;
                  return (
                    <button
                      key={id}
                      type="button"
                      onClick={() => onUpdate({ customPalette: id })}
                      className="flex min-h-[46px] items-center gap-2.5 rounded-2xl px-3.5 py-2 text-left text-xs font-semibold cursor-pointer border"
                      style={
                        active
                          ? {
                              backgroundColor: 'var(--m3-primary-container)',
                              color: 'var(--m3-on-primary-container)',
                              borderColor: 'var(--m3-primary)',
                            }
                          : {
                              backgroundColor: 'var(--m3-surface-container)',
                              borderColor: 'transparent',
                            }
                      }
                    >
                      <span
                        className="flex h-6 w-6 items-center justify-center rounded-full shrink-0"
                        style={{ backgroundColor: p.swatch }}
                      >
                        {active ? <Check className="h-3.5 w-3.5 text-white" /> : null}
                      </span>
                      <span className="truncate">{p.label}</span>
                    </button>
                  );
                })}
              </div>
            ) : null}
          </div>

          {/* Preview Deep Burgundy Prohibited Time Override */}
          <label className="flex min-h-[48px] items-center justify-between gap-4 rounded-2xl px-4 py-3 cursor-pointer" style={{ backgroundColor: 'var(--m3-surface-container)' }}>
            <span className="text-sm font-medium">{t.settings.previewBurgundy}</span>
            <input
              type="checkbox"
              checked={settings.simulateProhibited}
              onChange={(e) => onUpdate({ simulateProhibited: e.target.checked })}
              className="h-5 w-5 accent-[#7B112B] cursor-pointer"
            />
          </label>

          {/* Language & Font Size */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
            <div className="space-y-2">
              <p className="text-xs font-semibold m3-text-muted">{t.settings.language}</p>
              <div
                className="grid grid-cols-2 gap-1 rounded-full p-1"
                style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
              >
                {([
                  { id: 'en' as LanguageId, label: 'English' },
                  { id: 'bn' as LanguageId, label: 'বাংলা' },
                ]).map((l) => (
                  <button
                    key={l.id}
                    type="button"
                    onClick={() => onUpdate({ language: l.id })}
                    className="min-h-[40px] rounded-full text-sm font-semibold cursor-pointer"
                    style={
                      settings.language === l.id
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : undefined
                    }
                  >
                    {l.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2">
              <p className="text-xs font-semibold m3-text-muted">{t.settings.fontSize}</p>
              <div
                className="grid grid-cols-3 gap-1 rounded-full p-1"
                style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
              >
                {(['small', 'standard', 'large'] as FontSizeId[]).map((sz) => (
                  <button
                    key={sz}
                    type="button"
                    onClick={() => onUpdate({ fontSize: sz })}
                    className="min-h-[40px] rounded-full px-1 text-xs font-semibold cursor-pointer"
                    style={
                      settings.fontSize === sz
                        ? {
                            backgroundColor: 'var(--m3-primary)',
                            color: 'var(--m3-on-primary)',
                          }
                        : undefined
                    }
                  >
                    {t.settings[sz]}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* Reminders & Ringer State */}
        <section className="rounded-[2rem] p-6 m3-card space-y-5">
          <h2 className="text-base font-bold">{t.settings.reminders}</h2>

          <label className="flex min-h-[48px] items-center justify-between gap-4 rounded-2xl px-4 py-3 cursor-pointer" style={{ backgroundColor: 'var(--m3-surface-container)' }}>
            <span className="text-sm font-medium">{t.settings.enableReminder}</span>
            <input
              type="checkbox"
              checked={settings.reminderEnabled}
              onChange={(e) => onUpdate({ reminderEnabled: e.target.checked })}
              className="h-5 w-5 accent-[var(--m3-primary)] cursor-pointer"
            />
          </label>

          <div className="space-y-2">
            <div className="flex items-center justify-between text-xs font-semibold m3-text-muted">
              <span>{t.settings.minutesBefore}</span>
              <span className="font-mono-num">{formatNumber(settings.reminderMinutesBefore, lang)} min</span>
            </div>
            <div className="grid grid-cols-6 gap-1.5">
              {[5, 10, 15, 20, 30, 45].map((mins) => (
                <button
                  key={mins}
                  type="button"
                  onClick={() => onUpdate({ reminderMinutesBefore: mins })}
                  className="min-h-[42px] rounded-2xl text-xs font-semibold font-mono-num cursor-pointer"
                  style={
                    settings.reminderMinutesBefore === mins
                      ? {
                          backgroundColor: 'var(--m3-primary)',
                          color: 'var(--m3-on-primary)',
                        }
                      : {
                          backgroundColor: 'var(--m3-surface-container)',
                        }
                  }
                >
                  {formatNumber(mins, lang)}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-2">
            <p className="text-xs font-semibold m3-text-muted">{t.settings.alertMode}</p>
            <div
              className="grid grid-cols-3 gap-1 rounded-full p-1"
              style={{ backgroundColor: 'var(--m3-surface-container-high)' }}
            >
              {(['sound', 'vibrate', 'silent'] as ReminderAlertMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdate({ reminderMode: mode })}
                  className="min-h-[40px] rounded-full text-xs sm:text-sm font-semibold cursor-pointer"
                  style={
                    settings.reminderMode === mode
                      ? {
                          backgroundColor: 'var(--m3-primary)',
                          color: 'var(--m3-on-primary)',
                        }
                      : undefined
                  }
                >
                  {t.settings[mode]}
                </button>
              ))}
            </div>
          </div>

          <label className="flex min-h-[48px] items-center justify-between gap-4 rounded-2xl px-4 py-3 cursor-pointer" style={{ backgroundColor: 'var(--m3-surface-container)' }}>
            <span className="text-sm font-medium">{t.settings.respectRinger}</span>
            <input
              type="checkbox"
              checked={settings.respectRingerState}
              onChange={(e) => onUpdate({ respectRingerState: e.target.checked })}
              className="h-5 w-5 accent-[var(--m3-primary)] cursor-pointer"
            />
          </label>

          {/* Simulate phone ringer state to verify respect logic */}
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs m3-text-muted">
            <span>Phone ringer preview:</span>
            <div className="flex gap-1.5">
              {(['normal', 'vibrate', 'silent'] as const).map((r) => (
                <button
                  key={r}
                  type="button"
                  onClick={() => onUpdate({ simulateRinger: r })}
                  className="rounded-full px-3 py-1.5 font-semibold capitalize cursor-pointer"
                  style={
                    settings.simulateRinger === r
                      ? {
                          backgroundColor: 'var(--m3-primary-container)',
                          color: 'var(--m3-on-primary-container)',
                        }
                      : { backgroundColor: 'var(--m3-surface-container)' }
                  }
                >
                  {r}
                </button>
              ))}
            </div>
          </div>

          <button
            type="button"
            onClick={handleTestReminder}
            className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold cursor-pointer active:scale-[0.98] transition-transform"
            style={{
              backgroundColor: 'var(--m3-primary)',
              color: 'var(--m3-on-primary)',
            }}
          >
            <BellRing className="h-4 w-4 shrink-0" />
            <span>{t.settings.testTakbir}</span>
          </button>

          {audioFeedback ? <p className="text-xs m3-text-muted">{audioFeedback}</p> : null}
        </section>

        {/* Location & Calculation */}
        <section className="rounded-[2rem] p-6 m3-card space-y-5">
          <h2 className="text-base font-bold">{t.settings.location} & {t.settings.calculation}</h2>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={handleDetectGps}
              className="inline-flex min-h-[44px] items-center gap-2 rounded-full px-5 py-2 text-sm font-semibold cursor-pointer"
              style={{
                backgroundColor: 'var(--m3-primary)',
                color: 'var(--m3-on-primary)',
              }}
            >
              <LocateFixed className="h-4 w-4 shrink-0" />
              <span>{t.settings.detectGps}</span>
            </button>
          </div>
          {gpsStatus ? <p className="text-xs m3-text-muted">{gpsStatus}</p> : null}

          <div className="space-y-2.5">
            <input
              type="text"
              value={citySearch}
              onChange={(e) => setCitySearch(e.target.value)}
              placeholder={t.settings.manualLocation}
              className="w-full min-h-[44px] rounded-2xl px-4 text-sm outline-none border"
              style={{
                backgroundColor: 'var(--m3-surface)',
                borderColor: 'var(--m3-outline-variant)',
                color: 'var(--m3-on-surface)',
              }}
            />
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 max-h-44 overflow-y-auto pr-1">
              {filteredCities.map((c) => {
                const active = settings.selectedCity.id === c.id;
                return (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => onUpdate({ locationMode: 'manual', selectedCity: c })}
                    className="min-h-[42px] rounded-2xl px-3 py-2 text-left text-xs font-semibold cursor-pointer truncate"
                    style={
                      active
                        ? {
                            backgroundColor: 'var(--m3-primary-container)',
                            color: 'var(--m3-on-primary-container)',
                          }
                        : { backgroundColor: 'var(--m3-surface-container)' }
                    }
                  >
                    {c.name}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-2">
            <label htmlFor="calc-method" className="text-xs font-semibold m3-text-muted block">
              {t.settings.method}
            </label>
            <select
              id="calc-method"
              value={settings.calculationMethod}
              onChange={(e) => onUpdate({ calculationMethod: e.target.value as CalculationMethodId })}
              className="w-full min-h-[46px] rounded-2xl px-4 text-sm outline-none border cursor-pointer"
              style={{
                backgroundColor: 'var(--m3-surface)',
                borderColor: 'var(--m3-outline-variant)',
                color: 'var(--m3-on-surface)',
              }}
            >
              {CALCULATION_METHODS.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.label} ({m.region})
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-2">
            <p className="text-xs font-semibold m3-text-muted">{t.settings.madhab}</p>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              {([
                { id: 'shafi' as MadhabId, label: t.settings.shafi },
                { id: 'hanafi' as MadhabId, label: t.settings.hanafi },
              ]).map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => onUpdate({ madhab: m.id })}
                  className="min-h-[46px] rounded-2xl px-4 py-2 text-xs font-semibold cursor-pointer"
                  style={
                    settings.madhab === m.id
                      ? {
                          backgroundColor: 'var(--m3-primary)',
                          color: 'var(--m3-on-primary)',
                        }
                      : { backgroundColor: 'var(--m3-surface-container)' }
                  }
                >
                  {m.label}
                </button>
              ))}
            </div>
          </div>
        </section>

        {/* GitHub Releases Auto-Updater & Signing Pipeline */}
        <section className="rounded-[2rem] p-6 m3-card space-y-5">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-base font-bold">{t.settings.updates}</h2>
            <span className="font-mono-num text-xs m3-text-muted">v{settings.currentVersion}</span>
          </div>

          <div className="space-y-2">
            <label htmlFor="gh-repo" className="text-xs font-semibold m3-text-muted block">
              {t.settings.githubRepo}
            </label>
            <input
              id="gh-repo"
              type="text"
              value={settings.githubRepo}
              onChange={(e) => onUpdate({ githubRepo: e.target.value })}
              placeholder="owner/tawakkul"
              className="w-full min-h-[44px] rounded-2xl px-4 font-mono-num text-sm outline-none border"
              style={{
                backgroundColor: 'var(--m3-surface)',
                borderColor: 'var(--m3-outline-variant)',
                color: 'var(--m3-on-surface)',
              }}
            />
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={handleCheckUpdates}
              disabled={releaseState.status === 'loading'}
              className="inline-flex min-h-[48px] items-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold cursor-pointer disabled:opacity-60"
              style={{
                backgroundColor: 'var(--m3-primary)',
                color: 'var(--m3-on-primary)',
              }}
            >
              <RefreshCw className="h-4 w-4 shrink-0" />
              <span>{t.settings.checkUpdates}</span>
            </button>

            {releaseState.status === 'loading' ? (
              <ContainedLoadingIndicator size={36} label="Checking GitHub..." />
            ) : null}
          </div>

          {releaseState.message ? (
            <div
              className="flex flex-wrap items-center justify-between gap-3 rounded-2xl p-4 text-sm"
              style={{ backgroundColor: 'var(--m3-surface-container)' }}
            >
              <span>{releaseState.message}</span>
              {releaseState.apkUrl ? (
                <a
                  href={releaseState.apkUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1.5 font-semibold m3-text-primary hover:underline whitespace-nowrap shrink-0"
                >
                  <span>Download APK</span>
                  <ExternalLink className="h-3.5 w-3.5" />
                </a>
              ) : null}
            </div>
          ) : null}

          {/* Signing Secrets & CI Summary */}
          <div
            className="rounded-3xl p-4 space-y-3"
            style={{ backgroundColor: 'var(--m3-surface-container)' }}
          >
            <div className="flex items-center gap-2 text-sm font-semibold">
              <ShieldCheck className="h-4 w-4 m3-text-primary shrink-0" />
              <span>{t.settings.releasePipeline}</span>
            </div>
            <p className="text-xs m3-text-muted">
              Push to <span className="font-mono-num">main</span> triggers{' '}
              <span className="font-mono-num">.github/workflows/release.yml</span> to build an
              incremental signed APK and publish both the APK and source code to GitHub Releases.
            </p>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-1.5 text-xs font-mono-num m3-text-muted">
              {[
                'ANDROID_KEYSTORE_BASE64',
                'ANDROID_KEYSTORE_PASSWORD',
                'ANDROID_KEY_ALIAS',
                'ANDROID_KEY_PASSWORD',
              ].map((secret) => (
                <div key={secret} className="flex items-center gap-1.5 truncate">
                  <KeyRound className="h-3 w-3 m3-text-primary shrink-0" />
                  <span className="truncate">{secret}</span>
                </div>
              ))}
            </div>
            <div className="flex items-center gap-1.5 text-xs m3-text-muted pt-1">
              <GitBranch className="h-3.5 w-3.5 shrink-0" />
              <span>Package: com.tawakkul.app · Android project in /android</span>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}
