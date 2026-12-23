// This phone's location, read by the browser for store mode (DESIGN 20.15). It never leaves the phone.
import { Observable } from 'rxjs';
import type { LocationAccess, StoreLocationSource } from '../domain/grocery/storeModeTracker';
import type { LocationFix } from '../domain/grocery/storeMode';

const FIX_TIMEOUT_MS = 20_000;
const LAST_KNOWN_AGE_MS = 120_000;

const toFix = (p: GeolocationPosition): LocationFix => ({
  lat: p.coords.latitude,
  lng: p.coords.longitude,
  accuracyMeters: p.coords.accuracy,
  at: p.timestamp,
});

export class BrowserLocation implements StoreLocationSource {
  /** Allowed by a tap in this page, for a browser that can't be asked about it. */
  private allowed = false;

  constructor(
    private readonly nav: Pick<Navigator, 'geolocation' | 'permissions'> | undefined = globalThis.navigator,
  ) {}

  readonly access$ = new Observable<LocationAccess>((subscriber) => {
    const fallback = () => subscriber.next(this.allowed ? 'allowed' : 'off');
    if (!this.nav?.geolocation || !this.nav.permissions?.query) {
      fallback();
      return;
    }
    let status: PermissionStatus | null = null;
    const tell = () =>
      subscriber.next(status?.state === 'granted' || (status?.state === 'prompt' && this.allowed) ? 'allowed' : 'off');
    this.nav.permissions.query({ name: 'geolocation' }).then((answer) => {
      if (subscriber.closed) return;
      status = answer;
      status.addEventListener('change', tell);
      tell();
    }, fallback);
    return () => status?.removeEventListener('change', tell);
  });

  async request(): Promise<LocationAccess> {
    this.allowed = await this.position({ timeout: FIX_TIMEOUT_MS, maximumAge: LAST_KNOWN_AGE_MS }).then(
      () => true,
      // Allowed, but the phone couldn't say where it is yet.
      (e: GeolocationPositionError | undefined) => e !== undefined && e.code !== 1,
    );
    return this.allowed ? 'allowed' : 'off';
  }

  /** Only what the phone already knows: with no time to look, it answers from its last fix or not at all. */
  lastKnown(): Promise<LocationFix | null> {
    return this.position({ timeout: 0, maximumAge: LAST_KNOWN_AGE_MS }).then(toFix, () => null);
  }

  fixes(everyMs: number): Observable<LocationFix> {
    return new Observable((subscriber) => {
      const read = () =>
        void this.position({ enableHighAccuracy: true, timeout: FIX_TIMEOUT_MS, maximumAge: 0 }).then(
          (p) => subscriber.next(toFix(p)),
          () => undefined,
        );
      read();
      const timer = setInterval(read, everyMs);
      return () => clearInterval(timer);
    });
  }

  private position(options: PositionOptions): Promise<GeolocationPosition> {
    return new Promise((resolve, reject) => {
      if (!this.nav?.geolocation) reject(undefined);
      else this.nav.geolocation.getCurrentPosition(resolve, reject, options);
    });
  }
}
