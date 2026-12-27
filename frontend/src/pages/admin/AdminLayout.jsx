import { ClipboardList, Clock, Map } from 'lucide-react';
import { NavLink, Outlet } from 'react-router-dom';
import { Account } from '../../components/Account';
import { ErrorNote } from '../../components/ErrorNote';
import { Logo } from '../../components/Logo';
import { usePolling } from '../../lib/usePolling';
import { useSession } from '../../session/SessionContext';

const LINKS = [
  { to: '/app/admin', label: 'Overview', Icon: Map, end: true },
  { to: '/app/admin/late', label: 'Late orders', Icon: Clock },
  { to: '/app/admin/orders', label: 'All orders', Icon: ClipboardList },
];

/** Loads the city's figures once for all three pages, which read them with useOutletContext. */
export function AdminLayout() {
  const { api } = useSession();
  const { data, error } = usePolling(async () => {
    const [overview, late, { orders }] = await Promise.all([
      api('/api/ops/overview'),
      api('/api/ops/delays'),
      api('/api/orders'),
    ]);
    return { ...overview, late, orders };
  });

  return (
    <div className="portal theme-admin admin">
      <header className="admin__side">
        <Logo portal="Operations" />
        <nav aria-label="Main">
          {LINKS.map(({ to, label, Icon, end }) => (
            <NavLink key={to} to={to} end={end}>
              <Icon size={18} aria-hidden="true" />
              {label}
            </NavLink>
          ))}
        </nav>
        <Account />
      </header>
      <main className="admin__main">
        <ErrorNote message={error?.message} />
        {data && <Outlet context={data} />}
      </main>
    </div>
  );
}
