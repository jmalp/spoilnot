import { lazy, Suspense, useEffect, useMemo } from 'react';
import { drafts } from './core/drafts';
import { useObservable } from './core/hooks';
import { str } from './core/i18n';
import { NavProvider } from './core/NavProvider';
import { InviteCodes } from './domain/household';
import { quotaSignal } from './domain/quota';
import { HouseholdSessionProvider, useServices } from './core/services';
import { AuthFlow } from './ui/auth/AuthFlow';
import { GateScreen } from './ui/household/GateScreen';
import { Progress } from './ui/kit';
import { QuotaBanner } from './ui/Scaffold';

const AppShell = lazy(() => import('./ui/AppShell').then((m) => ({ default: m.AppShell })));

const PENDING_INVITE_KEY = 'spoilnot.pendingInviteCode';

function captureJoinCodeFromUrl(): void {
  const params = new URLSearchParams(window.location.search);
  const raw = params.get('join');
  if (!raw) return;
  const code = InviteCodes.normalize(raw);
  if (InviteCodes.isWellFormed(code)) {
    try {
      sessionStorage.setItem(PENDING_INVITE_KEY, code);
    } catch {
      // Private browsing without sessionStorage: GateScreen can still read the URL if not stripped.
    }
  }
  params.delete('join');
  const next = `${window.location.pathname}${params.toString() ? `?${params.toString()}` : ''}`;
  history.replaceState(history.state, '', next);
}

/** Chooses the top-level screen from the session (SpoilNotRoot): sign-in, the household gate, or the app. */
export function App() {
  useEffect(() => {
    captureJoinCodeFromUrl();
  }, []);
  const quotaReached = useObservable(quotaSignal.banner$, quotaSignal.isExhausted());
  // The quota banner (DESIGN 6.7) above whichever top-level screen shows (after v1, WEB-09): inside the shell it
  // could not show while the session reconnected, and the gate or sign-in had none.
  return (
    <div className={quotaReached ? 'sn-root sn-root--quota' : 'sn-root'}>
      {quotaReached && <QuotaBanner />}
      <div className="sn-root__screen">
        <RootScreen />
      </div>
    </div>
  );
}

function RootScreen() {
  const { session: manager, storeMode } = useServices();
  const session = useObservable(
    useMemo(() => manager.session$, [manager]),
    manager.session,
  );
  // A sheet's draft kept through a reload (core/drafts.ts) belongs to the household it was typed in.
  // When leaving a signed-in session (sign-out or removed from household), clear its history.state and strip
  // Settings or household-specific sub-routes from the URL while preserving cold deep links opened before sign-in.
  const outside = session.kind === 'signedOut' || session.kind === 'noHousehold';
  useEffect(() => {
    if (!outside) return;
    drafts.clear();
    storeMode.forget();
    const prev = history.state as { sn?: unknown; state?: { tab?: string } } | null;
    if (prev?.sn === true) {
      const tab = prev.state?.tab;
      const target =
        location.pathname.startsWith('/settings') &&
        tab &&
        ['home', 'pantry', 'plan', 'recipes', 'groceries'].includes(tab)
          ? `/${tab}`
          : location.pathname.startsWith('/recipes/') || location.pathname === '/insights'
            ? '/home'
            : location.pathname;
      history.replaceState(null, '', target);
    }
  }, [outside, storeMode]);
  switch (session.kind) {
    case 'loading':
      return (
        <div className="sn-centered sn-full" data-testid="screen_loading">
          <Progress label={str('loading')} />
        </div>
      );
    case 'signedOut':
      return <AuthFlow />;
    case 'noHousehold':
      return <GateScreen key={session.user.uid} session={session} />;
    case 'inHousehold':
      // Keyed so nothing from a previous household or account survives (DESIGN 9.1).
      return (
        <HouseholdSessionProvider key={`${session.user.uid}/${session.householdId}`} value={session}>
          <NavProvider>
            <Suspense
              fallback={
                <div className="sn-centered sn-full" data-testid="screen_loading">
                  <Progress label={str('loading')} />
                </div>
              }
            >
              <AppShell />
            </Suspense>
          </NavProvider>
        </HouseholdSessionProvider>
      );
  }
}
