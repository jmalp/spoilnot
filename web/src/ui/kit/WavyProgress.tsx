import { useId, useLayoutEffect, useState } from 'react';
import './look.css';

// WavyProgressBar's sizes in the app (DESIGN 20.6), in CSS pixels.
const STROKE = 4;
const WAVELENGTH = 40;
const AMPLITUDE = 3;
const GAP = 4;
const HEIGHT = STROKE + 2 * AMPLITUDE;
const MIDDLE = HEIGHT / 2;

/**
 * Material 3 Expressive wavy progress bar for In-Store Mode and Cook Mode timers: the done part waves, the rest is a
 * flat track that ends in a dot. Honors `prefers-reduced-motion: reduce` by pausing the wave animation.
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
  // Drawn at the bar's own width, so the wave keeps its length however wide the bar is.
  const [box, setBox] = useState<HTMLDivElement | null>(null);
  const [width, setWidth] = useState(240);
  useLayoutEffect(() => {
    if (!box) return;
    const measure = () => box.clientWidth > 0 && setWidth(box.clientWidth);
    measure();
    if (typeof ResizeObserver === 'undefined') return;
    const observer = new ResizeObserver(measure);
    observer.observe(box);
    return () => observer.disconnect();
  }, [box]);
  const start = STROKE / 2;
  const end = width - STROKE / 2;
  const fillEnd = start + (end - start) * clamped;
  // Both lines have round ends, so the gap starts half a stroke later on each side.
  const trackStart = clamped > 0.005 ? fillEnd + STROKE + GAP : start;
  // One wavelength past each end, so the sliding wave loops seamlessly.
  const wave = () => {
    const parts: string[] = [];
    for (let x = start; x <= end + WAVELENGTH; x += 2) {
      const y = MIDDLE + Math.sin(((x - start) / WAVELENGTH) * Math.PI * 2) * AMPLITUDE;
      parts.push(`${parts.length === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(2)}`);
    }
    return parts.join(' ');
  };
  return (
    <div
      ref={setBox}
      className={`sn-wavy ${className}`}
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={pct}
    >
      <svg className="sn-wavy__svg" viewBox={`0 0 ${width} ${HEIGHT}`} preserveAspectRatio="none" aria-hidden>
        <defs>
          <clipPath id={clipId}>
            <rect x="0" y="0" width={fillEnd + STROKE / 2} height={HEIGHT} />
          </clipPath>
        </defs>
        {clamped < 1 && (
          <>
            {trackStart < end && (
              <line
                x1={trackStart}
                y1={MIDDLE}
                x2={end}
                y2={MIDDLE}
                stroke={trackColor}
                strokeWidth={STROKE}
                strokeLinecap="round"
              />
            )}
            <circle cx={end} cy={MIDDLE} r={STROKE / 2} fill={color} />
          </>
        )}
        {clamped > 0.005 && (
          <g clipPath={`url(#${clipId})`}>
            <path
              d={wave()}
              stroke={color}
              className={`sn-wavy__wave ${animate && clamped < 1 ? 'sn-wavy__wave--animate' : ''}`}
            />
          </g>
        )}
      </svg>
    </div>
  );
}
