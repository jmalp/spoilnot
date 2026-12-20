import { useId } from 'react';
import './look.css';

/**
 * Material 3 Expressive wavy progress bar for In-Store Mode and Cook Mode timers.
 * Honors `prefers-reduced-motion: reduce` by pausing the wave animation.
 */
export function WavyProgress({
  progress,
  label,
  color = 'currentColor',
  trackColor = 'color-mix(in srgb, currentColor 22%, transparent)',
  animate = true,
  className = '',
}: {
  /** Fraction from 0 to 1. */
  progress: number;
  label?: string;
  color?: string;
  trackColor?: string;
  animate?: boolean;
  className?: string;
}) {
  const clipId = useId();
  const clamped = Math.max(0, Math.min(1, Number.isFinite(progress) ? progress : 0));
  const pct = Math.round(clamped * 100);
  const width = 240;
  const fillX = Math.max(0, Math.min(width, clamped * width));
  // Build a repeating sine-wave path slightly wider than the viewport so horizontal slide loops seamlessly.
  const wavePath = (() => {
    const parts: string[] = [];
    const wavelength = 24;
    const amp = 3.2;
    const cy = 6;
    for (let x = 0; x <= width + wavelength; x += 2) {
      const y = cy + Math.sin((x / wavelength) * Math.PI * 2) * amp;
      parts.push(`${x === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(2)}`);
    }
    return parts.join(' ');
  })();

  return (
    <div
      className={`sn-wavy ${className}`}
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={pct}
    >
      <svg className="sn-wavy__svg" viewBox={`0 0 ${width} 12`} preserveAspectRatio="none" aria-hidden>
        <defs>
          <clipPath id={clipId}>
            <rect x="0" y="0" width={fillX} height="12" />
          </clipPath>
        </defs>
        {clamped < 1 && (
          <line
            x1={Math.min(width - 2, fillX + 4)}
            y1="6"
            x2={width - 2}
            y2="6"
            stroke={trackColor}
            strokeWidth="3.5"
            strokeLinecap="round"
          />
        )}
        {clamped > 0.005 && (
          <g clipPath={`url(#${clipId})`}>
            <path
              d={wavePath}
              stroke={color}
              className={`sn-wavy__wave ${animate && clamped < 1 ? 'sn-wavy__wave--animate' : ''}`}
            />
          </g>
        )}
      </svg>
    </div>
  );
}
