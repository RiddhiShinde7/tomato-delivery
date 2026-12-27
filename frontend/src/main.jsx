import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import '@fontsource-variable/figtree';
import '@fontsource-variable/bricolage-grotesque';
import 'leaflet/dist/leaflet.css';
import './styles/themes.css';
import './styles/base.css';
import './styles/components.css';
import './styles/welcome.css';
import './styles/customer.css';
import './styles/kitchen.css';
import './styles/rider.css';
import './styles/admin.css';
import { App } from './App';
import { SessionProvider } from './session/SessionContext';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <SessionProvider>
        <App />
      </SessionProvider>
    </BrowserRouter>
  </StrictMode>,
);
