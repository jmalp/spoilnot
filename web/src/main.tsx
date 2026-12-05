import '@fontsource-variable/manrope';
import '@fontsource-variable/fredoka';
import './theme/base.css';
import './ui/kit/kit.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import './ui/wide.css';
import { ServicesProvider } from './core/services';
import { refuseListensForTests } from './data/firestore-rx';
import { createServices } from './data/services';
import { registerUpdates } from './core/updates';
import { followTheme } from './theme/follow';
import { applyTextScale } from './theme/textScale';

applyTextScale();
const services = createServices();
followTheme(services.preferences);
// This phone's time zone and push token, for the daily digest (DESIGN 10.2, 18.4).
services.deviceSync.start();
registerUpdates();
// The browser tests' way to refuse listeners as a project out of quota does (development builds only).
if (import.meta.env.DEV) Object.assign(window, { spoilnotTest: { refuseListens: refuseListensForTests } });

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ServicesProvider services={services}>
      <App />
    </ServicesProvider>
  </StrictMode>,
);
