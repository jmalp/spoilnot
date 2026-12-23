import { useEffect, useState } from 'react';
import { str } from '../../core/i18n';
import { isIos } from '../../core/install';
import { APP_BUILD, WEB_BUILD } from '../../core/version';
import { Button, Dialog, GroupHeading, IconTile, ListGroup, ListItem, PlainCard, Progress } from '../kit';
import { DetailScaffold } from '../Scaffold';
import { SHORTCUTS } from '../shortcuts';
import { useWide } from '../wide';
import './settings.css';

/** public/licenses.json, written by scripts/gen-licenses.ts. */
type Library = { name: string; version: string; license: string; url: string | null; text: number | null };
type Licenses = { texts: string[]; libraries: Library[] };

/**
 * Settings > About: version (the build number that config/app.minWebBuild is compared with, and the commit), privacy
 * summary and open source licenses (DESIGN 5.6). The licenses are fetched when the screen opens; the service worker
 * keeps them for offline use. The app's seven taps for a test crash have no web
 * counterpart: the web app sends no crash reports.
 */
export function AboutScreen({ onBack }: { onBack: () => void }) {
  const [licenses, setLicenses] = useState<Licenses | null>(null);
  const [open, setOpen] = useState<Library | null>(null);
  const wide = useWide();
  useEffect(() => {
    let active = true;
    fetch(`${import.meta.env.BASE_URL}licenses.json`)
      .then((response) => response.json() as Promise<Licenses>)
      .then(
        (value) => active && setLicenses(value),
        () => undefined,
      );
    return () => {
      active = false;
    };
  }, []);
  return (
    <DetailScaffold title={str('settings_about')} onBack={onBack} header="pushed" testId="screen_about">
      {/* The 2026-11 look (DESIGN 19): the version as a row, privacy on a plain card, the licenses' heading. */}
      <div className="sn-about">
        <ListGroup>
          <div className="sn-segment sn-about__version">
            <IconTile icon="round/info" />
            <span className="sn-row-lines">
              <span className="t-row-title" data-testid="about_version">
                {str(isIos() ? 'web_about_version' : 'web_about_version_web')}
              </span>
              <span className="t-row-supporting c-on-surface-variant" data-testid="about_build">
                {str('web_about_build', `${WEB_BUILD} (${APP_BUILD})`)}
              </span>
            </span>
          </div>
        </ListGroup>
        <PlainCard className="sn-about__privacy">
          <h2 className="t-section-title">{str('about_privacy_title')}</h2>
          <p className="t-body-large">{str(isIos() ? 'web_about_privacy_body' : 'web_about_privacy_body_web')}</p>
        </PlainCard>
        {/* The keyboard shortcuts of a wide window (DESIGN 18.9), listed where a computer user looks for them. */}
        {wide && (
          <PlainCard className="sn-about__shortcuts" data-testid="about_shortcuts">
            <h2 className="t-section-title">{str('web_shortcuts_title')}</h2>
            <dl className="sn-shortcuts">
              {(
                [
                  ['⌘K / Ctrl+K', str('web_shortcut_command')],
                  [SHORTCUTS.search, str('web_shortcut_search')],
                  [SHORTCUTS.add, str('web_shortcut_add')],
                  ['1 – 5', str('web_shortcut_tabs')],
                  ['← / →', str('web_shortcut_cook_steps')],
                ] as const
              ).map(([key, what]) => (
                <div key={key} className="sn-shortcuts__row">
                  <dt>
                    <kbd className="sn-kbd t-label-large">{key}</kbd>
                  </dt>
                  <dd className="t-body-large">{what}</dd>
                </div>
              ))}
            </dl>
          </PlainCard>
        )}
        <GroupHeading text={str('about_licenses')} />
      </div>
      {licenses ? (
        <div className="sn-licenses" data-testid="licenses">
          {licenses.libraries.map((library) => (
            <ListItem
              key={`${library.name}@${library.version}`}
              headline={library.name}
              supporting={`${library.version} · ${library.license}`}
              onClick={() => setOpen(library)}
            />
          ))}
        </div>
      ) : (
        <Progress />
      )}
      {open && licenses && (
        <Dialog
          title={open.name}
          onDismiss={() => setOpen(null)}
          actions={
            <>
              {open.url && (
                <Button variant="text" onClick={() => window.open(open.url!, '_blank', 'noopener,noreferrer')}>
                  {str('web_license_link')}
                </Button>
              )}
              <Button variant="text" onClick={() => setOpen(null)}>
                {str('action_ok')}
              </Button>
            </>
          }
        >
          {open.text !== null ? (
            <pre className="sn-license-text">{licenses.texts[open.text]}</pre>
          ) : (
            <p>{open.license}</p>
          )}
        </Dialog>
      )}
    </DetailScaffold>
  );
}
