import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { SessionProvider } from '../session/SessionContext';
import { signInAs } from './fakeBackend';

/** Shows a page the way the app does. Any other address shows its path, to check where a page leads. */
export function renderSignedIn(element, { role = 'CUSTOMER', path = '/', address = path } = {}) {
  signInAs(role);
  return render(
    <MemoryRouter initialEntries={[address]}>
      <SessionProvider>
        <Routes>
          <Route path={path} element={element} />
          <Route path="*" element={<p>Another page</p>} />
        </Routes>
      </SessionProvider>
    </MemoryRouter>,
  );
}
