import '@fontsource-variable/manrope';
import '@fontsource-variable/fredoka';
import './theme/base.css';
import './ui/kit/kit.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
// Load screen stylesheets before wide.css so lazy JS chunks never inject CSS after wide.css's @media overrides.
import './ui/forms.css';
import './ui/scaffold.css';
import './ui/shell.css';
import './ui/home/home.css';
import './ui/pantry/pantry.css';
import './ui/pantry/form.css';
import './ui/grocery/grocery.css';
import './ui/plan/plan.css';
import './ui/recipes/recipes.css';
import './ui/household/household.css';
import './ui/insights/insights.css';
import './ui/notifications/notifications.css';
import './ui/settings/settings.css';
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
