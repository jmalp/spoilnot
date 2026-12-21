import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';
import { str } from '../core/i18n';
import type { Tab } from '../core/navigation';
import { Icon, IconButton, PillField } from './kit';
import './shell.css';

export type BottomCardConfig = {
  query: string;
  onQueryChange: (value: string) => void;
  placeholder: string;
  clearLabel: string;
  actionLabel: string;
  onActionClick: () => void;
  onSubmit?: () => void;
  isQuickAdd?: boolean;
  actionEnabled?: boolean;
  fieldTestId?: string;
  actionTestId?: string;
  suggestions?: string[];
  onSuggestionClick?: (name: string) => void;
  hidden?: boolean;
  /** Optional floating pill toolbar that replaces the bottom card completely (multi-select or In-Store Mode). */
  replaceDock?: ReactNode;
};

type BottomCardContextValue = {
  enabled: boolean;
  configs: Partial<Record<Tab, BottomCardConfig>>;
  setConfig: (tab: Tab, config: BottomCardConfig | null) => void;
};

const BottomCardContext = createContext<BottomCardContextValue | null>(null);

export function BottomCardProvider({ enabled, children }: { enabled: boolean; children: ReactNode }) {
  const [configs, setConfigs] = useState<Partial<Record<Tab, BottomCardConfig>>>({});
  const setConfig = useCallback((tab: Tab, config: BottomCardConfig | null) => {
    setConfigs((prev) => {
      if (config === null) {
        if (!(tab in prev)) return prev;
        return Object.fromEntries(Object.entries(prev).filter(([k]) => k !== tab)) as Partial<
          Record<Tab, BottomCardConfig>
        >;
      }
      return { ...prev, [tab]: config };
    });
  }, []);
  return <BottomCardContext.Provider value={{ enabled, configs, setConfig }}>{children}</BottomCardContext.Provider>;
}

/**
 * Registers a compact mobile tab's contextual Search / Quick-Add pill + circular `+` button inside the unified bottom
 * card. Returns true when the bottom card is actively rendering it (compact mobile), so the screen omits its duplicate
 * top search bar / floating add button.
 */
export function useBottomCard(tab: Tab, config: BottomCardConfig | null): boolean {
  const ctx = useContext(BottomCardContext);
  const enabled = Boolean(ctx?.enabled && config !== null);
  // Keep latest callbacks in a ref so re-registering only fires when displayed values change.
  const latest = useRef(config);
  useEffect(() => {
    latest.current = config;
  });
  const setConfig = ctx?.setConfig;
  const query = config?.query ?? '';
  const placeholder = config?.placeholder ?? '';
  const clearLabel = config?.clearLabel ?? '';
  const actionLabel = config?.actionLabel ?? '';
  const isQuickAdd = config?.isQuickAdd ?? false;
  const actionEnabled = config?.actionEnabled ?? true;
  const fieldTestId = config?.fieldTestId;
  const actionTestId = config?.actionTestId;
  const hidden = config?.hidden ?? false;
  const hasReplaceDock = Boolean(config?.replaceDock);
  const suggestionsKey = (config?.suggestions ?? []).join('\u0000');

  useEffect(() => {
    if (!setConfig || !ctx?.enabled || !latest.current) {
      setConfig?.(tab, null);
      return;
    }
    setConfig(tab, {
      query,
      placeholder,
      clearLabel,
      actionLabel,
      isQuickAdd,
      actionEnabled,
      fieldTestId,
      actionTestId,
      hidden,
      replaceDock: latest.current.replaceDock,
      suggestions: suggestionsKey ? suggestionsKey.split('\u0000') : [],
      onQueryChange: (v) => latest.current?.onQueryChange(v),
      onActionClick: () => latest.current?.onActionClick(),
      onSubmit: () => latest.current?.onSubmit?.(),
      onSuggestionClick: (name) => latest.current?.onSuggestionClick?.(name),
    });
  }, [
    ctx?.enabled,
    setConfig,
    tab,
    query,
    placeholder,
    clearLabel,
    actionLabel,
    isQuickAdd,
    actionEnabled,
    fieldTestId,
    actionTestId,
    hidden,
    hasReplaceDock,
    config?.replaceDock,
    suggestionsKey,
  ]);

  useEffect(() => {
    return () => setConfig?.(tab, null);
  }, [setConfig, tab]);

  return enabled;
}

/** Unified compact mobile bottom card combining contextual search/quick-add with the 5 navigation tabs. */
export function BottomCardDock({
  activeTab,
  onTabRoot,
  tabs,
}: {
  activeTab: Tab;
  onTabRoot: boolean;
  tabs: ReactNode;
}) {
  const ctx = useContext(BottomCardContext);
  const [listening, setListening] = useState(false);
  const [voiceHint, setVoiceHint] = useState<string | null>(null);
  const config = onTabRoot ? ctx?.configs[activeTab] : undefined;
  useEffect(() => {
    if (!voiceHint) return;
    const t = window.setTimeout(() => setVoiceHint(null), 2600);
    return () => window.clearTimeout(t);
  }, [voiceHint]);
  const startVoice = () => {
    if (!config) return;
    type SpeechRec = {
      lang: string;
      interimResults: boolean;
      maxAlternatives: number;
      onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
      onerror: (() => void) | null;
      onend: (() => void) | null;
      start: () => void;
    };
    const w = window as unknown as {
      SpeechRecognition?: new () => SpeechRec;
      webkitSpeechRecognition?: new () => SpeechRec;
    };
    const Ctor = w.SpeechRecognition ?? w.webkitSpeechRecognition;
    if (!Ctor) {
      setVoiceHint(str('voice_not_supported'));
      return;
    }
    try {
      const rec = new Ctor();
      rec.lang = navigator.language || 'en-US';
      rec.interimResults = false;
      rec.maxAlternatives = 1;
      setListening(true);
      rec.onresult = (event) => {
        const text = event.results?.[0]?.[0]?.transcript?.trim();
        if (text) config.onQueryChange(text);
      };
      rec.onerror = () => setListening(false);
      rec.onend = () => setListening(false);
      rec.start();
    } catch {
      setListening(false);
      setVoiceHint(str('voice_not_supported'));
    }
  };
  if (config?.replaceDock) {
    return (
      <div className="sn-floating-dock" data-testid="bottom_card_floating">
        {config.replaceDock}
      </div>
    );
  }
  const showSearch = Boolean(config && !config.hidden);
  return (
    <div className="sn-bottom-card" data-testid="bottom_card">
      {voiceHint && (
        <div className="sn-bottom-card__voice-hint t-body-small" role="status">
          {voiceHint}
        </div>
      )}
      {showSearch && config && (
        <div className="sn-bottom-card__search-wrap">
          {config.suggestions && config.suggestions.length > 0 && config.query.trim() !== '' && (
            <div className="sn-bottom-card__suggestions" role="listbox">
              {config.suggestions.map((name) => (
                <button
                  key={name}
                  type="button"
                  className="sn-bottom-card__chip m3-state t-chip-label"
                  onClick={() => config.onSuggestionClick?.(name)}
                >
                  {name}
                </button>
              ))}
            </div>
          )}
          <div className="sn-bottom-card__row">
            <PillField
              value={config.query}
              onValueChange={config.onQueryChange}
              placeholder={listening ? str('voice_listening') : config.placeholder}
              leadingIcon={config.isQuickAdd ? 'round/bolt' : 'round/search'}
              type={config.isQuickAdd ? 'text' : 'search'}
              autoComplete="off"
              autoCapitalize={config.isQuickAdd ? 'words' : undefined}
              enterKeyHint={config.isQuickAdd ? 'done' : 'search'}
              data-testid={config.fieldTestId}
              className="sn-bottom-card__field"
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  config.onSubmit?.();
                }
              }}
              trailing={
                config.query ? (
                  <IconButton icon="round/clear" label={config.clearLabel} onClick={() => config.onQueryChange('')} />
                ) : (
                  <IconButton
                    icon="round/mic"
                    label={str('voice_quick_add')}
                    className={listening ? 'c-primary' : undefined}
                    data-testid="bottom_card_mic"
                    onClick={startVoice}
                  />
                )
              }
            />
            <button
              type="button"
              className="sn-pill-add m3-state sn-bottom-card__add"
              aria-label={config.actionLabel}
              title={config.actionLabel}
              disabled={config.actionEnabled === false}
              data-testid={config.actionTestId}
              onClick={config.onActionClick}
            >
              <Icon name="round/add" />
            </button>
          </div>
        </div>
      )}
      {tabs}
    </div>
  );
}
