import { useEffect, useState } from 'react';
import { keyboardInset } from './kit/BottomSheet';

/** How many px of the page the on-screen keyboard covers, so a list's last row can scroll clear of it. */
export function useKeyboardInset(enabled: boolean): number {
  const [inset, setInset] = useState(0);
  useEffect(() => {
    const viewport = window.visualViewport;
    if (!enabled || !viewport) return;
    const measure = () => setInset(keyboardInset(viewport, window.innerHeight));
    measure();
    viewport.addEventListener('resize', measure);
    viewport.addEventListener('scroll', measure);
    return () => {
      viewport.removeEventListener('resize', measure);
      viewport.removeEventListener('scroll', measure);
      setInset(0);
    };
  }, [enabled]);
  return inset;
}
