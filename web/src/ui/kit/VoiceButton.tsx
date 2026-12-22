import { useState } from 'react';
import { str } from '../../core/i18n';
import { IconButton } from './IconButton';
import { useSnackbars } from './Snackbar';

type SpeechRecognizer = {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
};

/** The microphone at the end of an empty search or add field (VoiceButton in the app): [onText] gets what was said. */
export function VoiceButton({ onText }: { onText: (text: string) => void }) {
  const snackbars = useSnackbars();
  const [listening, setListening] = useState(false);
  const listen = () => {
    const w = window as unknown as {
      SpeechRecognition?: new () => SpeechRecognizer;
      webkitSpeechRecognition?: new () => SpeechRecognizer;
    };
    const Recognizer = w.SpeechRecognition ?? w.webkitSpeechRecognition;
    if (!Recognizer) {
      snackbars.show(str('voice_not_supported'));
      return;
    }
    try {
      const recognizer = new Recognizer();
      recognizer.lang = navigator.language || 'en-US';
      recognizer.interimResults = false;
      recognizer.maxAlternatives = 1;
      recognizer.onresult = (event) => {
        const text = event.results[0]?.[0]?.transcript.trim();
        if (text) onText(text);
      };
      recognizer.onerror = () => setListening(false);
      recognizer.onend = () => setListening(false);
      recognizer.start();
      setListening(true);
    } catch {
      snackbars.show(str('voice_not_supported'));
    }
  };
  return (
    <IconButton
      icon="round/mic"
      label={str(listening ? 'voice_listening' : 'voice_quick_add')}
      className={listening ? 'c-primary' : undefined}
      data-testid="voice_input"
      onClick={listen}
    />
  );
}
