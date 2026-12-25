import { AnimatePresence, motion } from 'framer-motion';
import { BellRing, Check, Compass, Moon, Plus, Sun, X } from 'lucide-react';
import { useState } from 'react';
import type { TranslationPack } from '../lib/i18n';

export const M3_SPRING = {
  type: 'spring' as const,
  stiffness: 380,
  damping: 28,
  mass: 0.9,
};

export const M3_SNAPPY = {
  type: 'spring' as const,
  stiffness: 520,
  damping: 34,
};

/**
 * Material 3 Expressive Wavy Linear Progress Indicator
 * Shows elapsed vs remaining progress of the active Waqt with fluid wave motion.
 */
export function WavyProgressBar({
  progress,
  height = 20,
  ariaLabel,
}: {
  progress: number;
  height?: number;
  ariaLabel: string;
}) {
  const clamped = Math.max(0.02, Math.min(1, progress));
  const pct = clamped * 100;

  return (
    <div
      className="relative w-full select-none overflow-hidden"
      style={{ height }}
      role="progressbar"
      aria-valuenow={Math.round(pct)}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-label={ariaLabel}
    >
      {/* Inactive track */}
      <div
        className="absolute right-0 top-1/2 h-[6px] -translate-y-1/2 rounded-full transition-all duration-500"
        style={{
          left: `calc(${pct}% + 6px)`,
          backgroundColor: 'color-mix(in srgb, var(--m3-on-surface) 14%, transparent)',
        }}
      />

      {/* End stop indicator dot (M3 Expressive standard) */}
      <div
        className="absolute right-0.5 top-1/2 h-1.5 w-1.5 -translate-y-1/2 rounded-full"
        style={{ backgroundColor: 'var(--m3-primary)' }}
      />

      {/* Active wavy stroke clipped to elapsed width */}
      <div
        className="absolute left-0 top-0 bottom-0 overflow-hidden"
        style={{ width: `${pct}%` }}
      >
        <svg
          className="h-full w-[calc(100%+48px)] m3-wave-motion"
          viewBox="0 0 600 24"
          preserveAspectRatio="none"
        >
          <path
            d="M0 12 Q 12 4, 24 12 T 48 12 T 72 12 T 96 12 T 120 12 T 144 12 T 168 12 T 192 12 T 216 12 T 240 12 T 264 12 T 288 12 T 312 12 T 336 12 T 360 12 T 384 12 T 408 12 T 432 12 T 456 12 T 480 12 T 504 12 T 528 12 T 552 12 T 576 12 T 600 12"
            fill="none"
            stroke="var(--m3-primary)"
            strokeWidth="5"
            strokeLinecap="round"
          />
        </svg>
      </div>

      {/* Expressive rounded handle mark */}
      <div
        className="absolute top-1/2 h-4 w-[4px] -translate-x-1/2 -translate-y-1/2 rounded-full transition-all duration-500"
        style={{
          left: `${pct}%`,
          backgroundColor: 'var(--m3-primary)',
        }}
      />
    </div>
  );
}

/**
 * Material 3 Expressive Contained Loading Indicator
 * Morphing polygon shape inside a tinted container.
 */
export function ContainedLoadingIndicator({
  size = 44,
  label,
}: {
  size?: number;
  label?: string;
}) {
  return (
    <div className="inline-flex items-center gap-3" role="status" aria-live="polite">
      <div
        className="flex items-center justify-center rounded-full"
        style={{
          width: size,
          height: size,
          backgroundColor: 'var(--m3-primary-container)',
        }}
      >
        <motion.div
          animate={{ rotate: 360 }}
          transition={{ duration: 4.5, repeat: Infinity, ease: 'linear' }}
          className="m3-morph-blob"
          style={{
            width: Math.round(size * 0.5),
            height: Math.round(size * 0.5),
            backgroundColor: 'var(--m3-primary)',
          }}
        />
      </div>
      {label ? <span className="text-sm font-medium m3-text-muted">{label}</span> : null}
    </div>
  );
}

/**
 * Crisp monochrome vector silhouette derived directly from the user's attached
 * Tawakkul mosque-arch icon, used for Pixel 8a themed/monochrome adaptive previews.
 */
export function MosqueArchGlyph({
  className = 'w-6 h-6',
  color = 'currentColor',
}: {
  className?: string;
  color?: string;
}) {
  return (
    <svg viewBox="0 0 108 108" fill="none" className={className} aria-hidden="true">
      {/* Outer stepped Islamic arch */}
      <path
        d="M54 21 C50 26.5 40 31 38.5 39 L34 39 L34 46 L27 46 L27 81 L81 81 L81 46 L74 46 L74 39 L69.5 39 C68 31 58 26.5 54 21 Z"
        stroke={color}
        strokeWidth="4.2"
        strokeLinejoin="miter"
        fill="none"
      />
      {/* Inner dome */}
      <path
        d="M36 79 L36 74 L39.5 74 C36.5 68.5 38.5 60 44.5 56.5 C48.5 54 52 51.5 54 47.5 C56 51.5 59.5 54 63.5 56.5 C69.5 60 71.5 68.5 68.5 74 L72 74 L72 79 Z"
        fill={color}
      />
      {/* Finial neck */}
      <circle cx="54" cy="45.8" r="2.2" fill={color} />
      <rect x="53.1" y="40.5" width="1.8" height="4" fill={color} />
      {/* Crescent */}
      <path
        d="M54 32 A5.2 5.2 0 1 0 58.6 34.8 A4.1 4.1 0 1 1 54 32 Z"
        fill={color}
      />
    </svg>
  );
}

/**
 * Material 3 Expressive FAB Menu with shape-morphing trigger and spring-staggered actions.
 */
export function ExpressiveFabMenu({
  t,
  isDark,
  onQuickLog,
  onTestReminder,
  onToggleTheme,
  onOpenQibla,
}: {
  t: TranslationPack;
  isDark: boolean;
  onQuickLog: () => void;
  onTestReminder: () => void;
  onToggleTheme: () => void;
  onOpenQibla: () => void;
}) {
  const [open, setOpen] = useState(false);

  const actions = [
    { id: 'log', label: t.fab.quickLog, icon: Check, onClick: onQuickLog },
    { id: 'reminder', label: t.fab.testReminder, icon: BellRing, onClick: onTestReminder },
    { id: 'qibla', label: t.fab.findQibla, icon: Compass, onClick: onOpenQibla },
    { id: 'theme', label: t.fab.toggleTheme, icon: isDark ? Sun : Moon, onClick: onToggleTheme },
  ];

  return (
    <div className="fixed right-4 bottom-24 z-40 flex flex-col items-end gap-2.5 md:bottom-8 md:right-8">
      <AnimatePresence>
        {open ? (
          <div className="flex flex-col items-end gap-2.5">
            {actions.map((action, index) => {
              const Icon = action.icon;
              return (
                <motion.button
                  key={action.id}
                  initial={{ opacity: 0, y: 14, scale: 0.85 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, y: 10, scale: 0.85 }}
                  transition={{ ...M3_SPRING, delay: (actions.length - 1 - index) * 0.035 }}
                  onClick={() => {
                    action.onClick();
                    setOpen(false);
                  }}
                  className="flex min-h-[44px] items-center gap-3 rounded-full px-5 py-2.5 text-sm font-semibold shadow-md whitespace-nowrap shrink-0 cursor-pointer active:scale-95 transition-transform"
                  style={{
                    backgroundColor: 'var(--m3-primary-container)',
                    color: 'var(--m3-on-primary-container)',
                  }}
                >
                  <span>{action.label}</span>
                  <Icon className="h-4 w-4 shrink-0" />
                </motion.button>
              );
            })}
          </div>
        ) : null}
      </AnimatePresence>

      <motion.button
        type="button"
        onClick={() => setOpen((v) => !v)}
        whileTap={{ scale: 0.92 }}
        animate={{
          borderRadius: open ? 999 : 18,
          rotate: open ? 90 : 0,
        }}
        transition={M3_SPRING}
        aria-label={open ? 'Close actions menu' : 'Open quick actions menu'}
        aria-expanded={open}
        className="flex h-14 w-14 items-center justify-center shadow-lg cursor-pointer"
        style={{
          backgroundColor: 'var(--m3-primary)',
          color: 'var(--m3-on-primary)',
        }}
      >
        {open ? <X className="h-6 w-6" /> : <Plus className="h-6 w-6" />}
      </motion.button>
    </div>
  );
}
