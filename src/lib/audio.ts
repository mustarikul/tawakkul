import type { NotificationToneId, ReminderAlertMode } from './types';

export function triggerHaptic(pattern: number | number[] = 12): void {
  if (typeof navigator !== 'undefined' && 'vibrate' in navigator) {
    try {
      navigator.vibrate(pattern);
    } catch {
      // Ignore if blocked by browser policy
    }
  }
}

export const haptics = {
  tick: () => triggerHaptic(12),
  segment: () => triggerHaptic(18),
  press: () => triggerHaptic(24),
  confirm: () => triggerHaptic([16, 26, 22]),
  reject: () => triggerHaptic([34, 24, 26]),
  forStatus: (status: 'in_time' | 'qaza' | 'missed') => {
    if (status === 'in_time') haptics.confirm();
    else if (status === 'qaza') haptics.press();
    else haptics.reject();
  },
};

export const NOTIFICATION_TONES: Array<{ id: NotificationToneId; label: string }> = [
  { id: 'chime', label: 'Chime' },
  { id: 'bell', label: 'Soft Bell' },
  { id: 'pulse', label: 'Warm Pulse' },
  { id: 'system', label: 'Default' },
];

/**
 * Plays a clean synthesized notification tone while strictly respecting the
 * device / simulated ringer state.
 */
export function playNotificationPreview(
  mode: ReminderAlertMode,
  tone: NotificationToneId,
  respectRinger: boolean,
  ringerState: 'normal' | 'vibrate' | 'silent'
): { outcome: 'sound' | 'vibrate' | 'silent'; note: string } {
  const effective: 'sound' | 'vibrate' | 'silent' = respectRinger
    ? ringerState === 'silent'
      ? 'silent'
      : ringerState === 'vibrate'
        ? mode === 'silent'
          ? 'silent'
          : 'vibrate'
        : mode
    : mode;

  if (effective === 'silent') {
    return { outcome: 'silent', note: 'Silent — honored phone ringer state.' };
  }

  if (effective === 'vibrate') {
    triggerHaptic([70, 50, 110]);
    return { outcome: 'vibrate', note: 'Vibrated — honored alert mode / ringer state.' };
  }

  triggerHaptic([30, 30, 50]);
  try {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (AudioCtx) {
      const ctx = new AudioCtx();
      const now = ctx.currentTime;
      const pattern: Array<{ freq: number; delay: number; dur: number; type: OscillatorType }> =
        tone === 'bell'
          ? [
              { freq: 587.33, delay: 0, dur: 0.9, type: 'sine' },
              { freq: 880, delay: 0.04, dur: 0.7, type: 'sine' },
            ]
          : tone === 'pulse'
            ? [
                { freq: 392, delay: 0, dur: 0.25, type: 'triangle' },
                { freq: 493.88, delay: 0.28, dur: 0.35, type: 'triangle' },
              ]
            : tone === 'system'
              ? [
                  { freq: 523.25, delay: 0, dur: 0.22, type: 'sine' },
                  { freq: 659.25, delay: 0.18, dur: 0.32, type: 'sine' },
                ]
              : [
                  { freq: 440, delay: 0, dur: 0.45, type: 'sine' },
                  { freq: 554.37, delay: 0.16, dur: 0.5, type: 'sine' },
                  { freq: 659.25, delay: 0.32, dur: 0.65, type: 'sine' },
                ];

      pattern.forEach((n) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = n.type;
        osc.frequency.setValueAtTime(n.freq, now + n.delay);
        gain.gain.setValueAtTime(0.0001, now + n.delay);
        gain.gain.exponentialRampToValueAtTime(0.09, now + n.delay + 0.03);
        gain.gain.exponentialRampToValueAtTime(0.0001, now + n.delay + n.dur);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now + n.delay);
        osc.stop(now + n.delay + n.dur + 0.05);
      });
    }
  } catch {
    // AudioContext unavailable
  }

  return { outcome: 'sound', note: `Notification tone played (${tone}).` };
}
