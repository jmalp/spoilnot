import { useMemo, useState } from 'react';
import { combineLatest, map } from 'rxjs';
import { messageId } from '../../core/errors';
import { useAction, useObservable } from '../../core/hooks';
import { plural, str } from '../../core/i18n';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import { NotificationPrompt, NotificationRules } from '../../domain/notifications';
import { ExportFormat } from '../../domain/settings/export';
import { today } from '../../domain/time';
import { ActionRow, Button, Dialog, ErrorText, Icon, ListGroup, PlainCard, SwitchRow, useSnackbars } from '../kit';
import { PasswordField } from '../forms';
import { DetailScaffold, userInitials } from '../Scaffold';
import { useWide } from '../wide';
import { formatHour, useNotificationPrefs, usePushStatus } from '../notifications/reminders';
import { AboutGroup, AppearanceCard, DataSection, SmartAutomationsSection } from './SettingsSections';
import { useDeleteAccount } from './DeleteAccount';
import { UnsyncedSignOutDialog } from '../household/UnsyncedSignOut';
import '../household/household.css';
import './settings.css';

/** The steps of Clear household data: an "are you sure" step, then the owner's password. */
type ClearStep = 'none' | 'areYouSure' | 'password';

/** Saves [text] as a download: Safari asks, then keeps it in Files > Downloads (the app's Save dialog). */
function download(name: string, text: string) {
  const url = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = name;
  document.body.append(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

/**
 * Settings (DESIGN 5.6, 19.12) in the 2026-11 look: the account as the highlight card, Household and Notifications,
 * Appearance, Data and About as groups of rows, then Sign out as a full-width tonal button, Delete account and, for the
 * owner, Clear household data.
 */
export function SettingsScreen({
  onBack,
  onOpenHousehold,
  onOpenNotifications,
  onOpenAbout,
}: {
  onBack: () => void;
  onOpenHousehold: () => void;
  onOpenNotifications: () => void;
  onOpenAbout: () => void;
}) {
  const me = useHouseholdSession();
  const { session, auth, users, households, exporter, preferences, clock } = useServices();
  const {
    themeMode,
    colorTheme,
    weekStart,
    keyboardShortcuts,
    autoGeofence,
    autoExitUnpack,
    autoRouteStore,
    autoFreezeThawExpiry,
    quietBestBefore,
  } = usePreferences();
  const wide = useWide();
  const snackbars = useSnackbars();
  const action = useAction();
  const deleteAccount = useDeleteAccount();
  const [clearStep, setClearStep] = useState<ClearStep>('none');
  // Sign out asks first when changes haven't synced yet (after v1).
  const [askUnsynced, setAskUnsynced] = useState(false);
  const signOut = (evenIfUnsynced = false) =>
    void action.run(async () => {
      setAskUnsynced(false);
      if (!(await session.signOut(evenIfUnsynced))) setAskUnsynced(true);
    });
  const notifications = useNotificationPrefs();
  const blocked = NotificationPrompt.blockedHere(usePushStatus(), notifications?.enabled ?? null);
  const household = useObservable(
    useMemo(
      () =>
        combineLatest([households.observeHousehold(me.householdId), households.observeMembers(me.householdId)]).pipe(
          map(([h, members]) =>
            h ? { name: h.name, memberCount: members.length, customLocations: h.customLocations ?? [] } : null,
          ),
        ),
      [households, me.householdId],
    ),
    null,
  );

  return (
    <DetailScaffold
      title={str('settings')}
      eyebrow={str('settings_eyebrow')}
      onBack={onBack}
      header="pushed"
      testId="screen_settings"
    >
      <div className="sn-settings">
        <ErrorText text={clearStep === 'none' && action.error ? str(action.error) : null} />
        <AccountCard
          name={me.displayName}
          email={me.user.email ?? ''}
          householdSubtitle={
            household
              ? `${household.name} · ${str(me.role === 'owner' ? 'settings_role_owner' : 'settings_role_member')}`
              : null
          }
          onInvite={onOpenHousehold}
        />
        <ListGroup>
          <ActionRow
            icon="round/group"
            title={str('settings_household')}
            summary={
              household
                ? plural('settings_household_summary', household.memberCount, household.name, household.memberCount)
                : undefined
            }
            summaryTestId="household_summary"
            onClick={onOpenHousehold}
            opensPage
            testId="row_household"
          />
          <ActionRow
            icon={blocked ? 'round/notifications_off' : 'round/notifications'}
            title={str('settings_notifications')}
            // "Off on this phone" when the reminder is on but this phone can't show it (after v1, review UX-02).
            summary={
              notifications &&
              (!notifications.enabled
                ? str('settings_notifications_off')
                : blocked
                  ? str('settings_notifications_blocked')
                  : str('settings_notifications_on', formatHour(NotificationRules.hour(notifications))))
            }
            onClick={onOpenNotifications}
            opensPage
            testId="row_notifications"
          />
          {household && (
            <div className="sn-segment sn-custom-places-row" data-testid="row_custom_places">
              <div className="sn-custom-places-row__head">
                <span className="t-row-title">{str('household_locations_title')}</span>
                <span className="t-body-small c-on-surface-variant">
                  {str('settings_custom_places_count', household.customLocations.length, 6)}
                </span>
              </div>
              <div className="sn-custom-places-row__chips">
                {household.customLocations.map((loc) => (
                  <span key={loc} className="sn-custom-place-chip">
                    {loc}
                  </span>
                ))}
                <button
                  type="button"
                  className="sn-custom-place-chip sn-custom-place-chip--add m3-state"
                  onClick={onOpenHousehold}
                >
                  {str('settings_add_place_chip')}
                </button>
              </div>
            </div>
          )}
        </ListGroup>
        <SmartAutomationsSection
          autoGeofence={autoGeofence}
          autoExitUnpack={autoExitUnpack}
          autoRouteStore={autoRouteStore}
          autoFreezeThawExpiry={autoFreezeThawExpiry}
          quietBestBefore={quietBestBefore}
          onAutoGeofence={(on) => preferences.set({ autoGeofence: on })}
          onAutoExitUnpack={(on) => preferences.set({ autoExitUnpack: on })}
          onAutoRouteStore={(on) => preferences.set({ autoRouteStore: on })}
          onAutoFreezeThawExpiry={(on) => preferences.set({ autoFreezeThawExpiry: on })}
          onQuietBestBefore={(on) => preferences.set({ quietBestBefore: on })}
        />
        <AppearanceCard
          themeMode={themeMode}
          colorTheme={colorTheme}
          units={me.units}
          weekStart={weekStart}
          onThemeMode={(mode) => preferences.set({ themeMode: mode })}
          onColorTheme={(theme) => preferences.set({ colorTheme: theme })}
          onUnits={(units) => void action.run(() => users.setUnits(me.user.uid, units))}
          onWeekStart={(choice) => preferences.set({ weekStart: choice })}
        />
        <DataSection
          busy={action.busy}
          onExport={() =>
            void action.run(async () => {
              // Read from the server first: offline this fails with "You're offline" and nothing is downloaded. The
              // failure shows as a snackbar by the button, as "Export saved" does, not at the top of the screen.
              let json: string;
              try {
                json = await exporter.export(me.householdId, me.user.uid);
              } catch (error) {
                snackbars.show(str(messageId(error)));
                return;
              }
              download(ExportFormat.fileName(today(clock)), json);
              snackbars.show(str('settings_exported'));
            })
          }
        />
        {wide && (
          <ListGroup>
            <SwitchRow
              icon="round/keyboard"
              title={str('web_shortcuts_toggle')}
              summary={str('web_shortcuts_toggle_help')}
              checked={keyboardShortcuts}
              onCheckedChange={(on) => preferences.set({ keyboardShortcuts: on })}
              testId="switch_keyboard_shortcuts"
            />
          </ListGroup>
        )}
        <AboutGroup onOpenAbout={onOpenAbout} />
        <Button
          variant="tonal"
          full
          large
          icon="round/logout"
          className="t-button-medium sn-settings__sign-out"
          disabled={action.busy}
          onClick={() => signOut()}
        >
          {str('action_sign_out')}
        </Button>
        <Button
          variant="text"
          danger
          full
          large
          disabled={action.busy}
          onClick={() => {
            action.clearError();
            deleteAccount.open();
          }}
        >
          <span className="t-button-medium">{str('action_delete_account')}</span>
        </Button>
        {me.role === 'owner' && (
          <Button
            variant="text"
            danger
            full
            large
            disabled={action.busy}
            onClick={() => {
              action.clearError();
              setClearStep('areYouSure');
            }}
            data-testid="button_clear_household"
          >
            <span className="t-button-medium">{str('action_clear_household')}</span>
          </Button>
        )}
      </div>
      {clearStep === 'areYouSure' && (
        <Dialog
          title={str('clear_household_title')}
          titleClassName="t-dialog-title"
          onDismiss={() => setClearStep('none')}
          actions={
            <>
              <Button variant="text" onClick={() => setClearStep('none')}>
                {str('action_cancel')}
              </Button>
              <Button variant="text" danger onClick={() => setClearStep('password')} data-testid="clear_household_yes">
                {str('clear_household_yes')}
              </Button>
            </>
          }
        >
          <p>{str('clear_household_body', household?.name ?? '')}</p>
        </Dialog>
      )}
      {clearStep === 'password' && (
        <PasswordConfirmDialog
          title={str('clear_household_password_title')}
          body={str('clear_household_password_body')}
          action={str('clear_household_confirm')}
          busy={action.busy}
          error={action.error && str(action.error)}
          onDismiss={() => {
            action.clearError();
            setClearStep('none');
          }}
          onConfirm={(password) =>
            void action.run(async () => {
              await auth.verifyPassword(password);
              const outcome = await households.resetData(me.householdId, { uid: me.user.uid, name: me.displayName });
              setClearStep('none');
              snackbars.show(str(outcome === 'cleared' ? 'clear_household_done' : 'clear_household_when_online'));
            })
          }
        />
      )}
      {askUnsynced && <UnsyncedSignOutDialog onSignOut={() => signOut(true)} onDismiss={() => setAskUnsynced(false)} />}
      {deleteAccount.dialog}
    </DetailScaffold>
  );
}

/**
 * The account profile card (spoilnot-tactile-mobile): crisp white outlined 24px card with deep-green circular
 * initials avatar, name, household role + email, and circular invite QR pill button.
 */
function AccountCard({
  name,
  email,
  householdSubtitle,
  onInvite,
}: {
  name: string;
  email: string;
  householdSubtitle: string | null;
  onInvite: () => void;
}) {
  const initials = userInitials(name) ?? name.trim().charAt(0).toUpperCase();
  return (
    <PlainCard className="sn-account-card" data-testid="card_account">
      <div className="sn-account-card__who">
        <span className="sn-account-card__avatar" aria-hidden>
          {initials || <Icon name="round/person" size={22} />}
        </span>
        <div className="sn-account-card__names">
          <span className="t-card-title">{name}</span>
          {householdSubtitle && <span className="t-body-small c-on-surface-variant">{householdSubtitle}</span>}
          <span className="t-body-small c-on-surface-variant sn-account-card__email" data-testid="account_email">
            {email}
          </span>
        </div>
        <button
          type="button"
          className="sn-account-card__qr m3-state"
          aria-label={str('settings_household')}
          onClick={onInvite}
        >
          <Icon name="round/qr_code_2" size={18} />
        </button>
      </div>
    </PlainCard>
  );
}

/** A password field with a destructive action, for the last step of Clear household data. */
function PasswordConfirmDialog({
  title,
  body,
  action,
  busy,
  error,
  onDismiss,
  onConfirm,
}: {
  title: string;
  body: string;
  action: string;
  busy: boolean;
  error: string | null;
  onDismiss: () => void;
  onConfirm: (password: string) => void;
}) {
  const [password, setPassword] = useState('');
  return (
    <Dialog
      title={title}
      titleClassName="t-dialog-title"
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            danger
            disabled={busy || password === ''}
            onClick={() => onConfirm(password)}
            data-testid="clear_household_confirm"
          >
            {action}
          </Button>
        </>
      }
    >
      <div className="sn-dialog-form">
        <p>{body}</p>
        <PasswordField value={password} onValueChange={setPassword} />
        <ErrorText text={error} />
      </div>
    </Dialog>
  );
}
