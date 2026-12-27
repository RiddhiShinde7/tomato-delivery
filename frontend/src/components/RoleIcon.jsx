import { Bike, ChefHat, LayoutDashboard, UserRound } from 'lucide-react';

const ICONS = { CUSTOMER: UserRound, RESTAURANT: ChefHat, RIDER: Bike, ADMIN: LayoutDashboard };

export const ROLE_NAMES = { CUSTOMER: 'Customer', RESTAURANT: 'Restaurant', RIDER: 'Rider', ADMIN: 'Operations' };

export function RoleIcon({ role, size = 20 }) {
  const Icon = ICONS[role];
  return <Icon size={size} aria-hidden="true" />;
}
