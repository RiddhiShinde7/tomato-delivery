import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { AdminLayout } from './pages/admin/AdminLayout';
import { AllOrdersPage } from './pages/admin/AllOrdersPage';
import { LateOrdersPage } from './pages/admin/LateOrdersPage';
import { OverviewPage } from './pages/admin/OverviewPage';
import { CustomerLayout } from './pages/customer/CustomerLayout';
import { MenuPage } from './pages/customer/MenuPage';
import { OrderPage } from './pages/customer/OrderPage';
import { OrdersPage } from './pages/customer/OrdersPage';
import { RestaurantsPage } from './pages/customer/RestaurantsPage';
import { KitchenPage } from './pages/restaurant/KitchenPage';
import { RiderPage } from './pages/rider/RiderPage';
import { WelcomePage } from './pages/WelcomePage';
import { homeOf, useSession } from './session/SessionContext';

/** Lets in one role only. */
function Only({ role }) {
  const { user } = useSession();
  if (!user) return <Navigate to="/" replace />;
  if (user.role !== role) return <Navigate to={homeOf(user)} replace />;
  return <Outlet />;
}

function Start() {
  const { user } = useSession();
  return user ? <Navigate to={homeOf(user)} replace /> : <WelcomePage />;
}

export function App() {
  return (
    <Routes>
      <Route path="/" element={<Start />} />

      <Route element={<Only role="CUSTOMER" />}>
        <Route path="/app/customer" element={<CustomerLayout />}>
          <Route index element={<RestaurantsPage />} />
          <Route path="restaurants/:id" element={<MenuPage />} />
          <Route path="orders" element={<OrdersPage />} />
          <Route path="orders/:id" element={<OrderPage />} />
        </Route>
      </Route>

      <Route element={<Only role="RESTAURANT" />}>
        <Route path="/app/restaurant" element={<KitchenPage />} />
      </Route>

      <Route element={<Only role="RIDER" />}>
        <Route path="/app/rider" element={<RiderPage />} />
      </Route>

      <Route element={<Only role="ADMIN" />}>
        <Route path="/app/admin" element={<AdminLayout />}>
          <Route index element={<OverviewPage />} />
          <Route path="late" element={<LateOrdersPage />} />
          <Route path="orders" element={<AllOrdersPage />} />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
