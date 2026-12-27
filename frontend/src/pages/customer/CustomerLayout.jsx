import { Receipt, Store } from 'lucide-react';
import { NavLink, Outlet } from 'react-router-dom';
import { Account } from '../../components/Account';
import { Logo } from '../../components/Logo';

const LINKS = [
  { to: '/app/customer', label: 'Restaurants', Icon: Store, end: true },
  { to: '/app/customer/orders', label: 'Orders', Icon: Receipt },
];

/** On phones, the links move to the bottom of the screen. */
export function CustomerLayout() {
  return (
    <div className="portal theme-customer">
      <header className="topbar">
        <div className="topbar__inner">
          <Logo />
          <nav className="tabs" aria-label="Main">
            {LINKS.map(({ to, label, Icon, end }) => (
              <NavLink key={to} to={to} end={end} className="tabs__link">
                <Icon size={20} aria-hidden="true" />
                {label}
              </NavLink>
            ))}
          </nav>
          <Account />
        </div>
      </header>
      <main className="page">
        <Outlet />
      </main>
    </div>
  );
}
