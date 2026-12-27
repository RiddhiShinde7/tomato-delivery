import { LogOut } from 'lucide-react';
import { useSession } from '../session/SessionContext';

/** The signed-in person's name and the sign-out button. */
export function Account() {
  const { user, signOut } = useSession();
  return (
    <div className="account">
      <span className="account__name">{user.name}</span>
      <button className="account__leave" aria-label="Sign out" onClick={signOut}>
        <LogOut size={18} aria-hidden="true" />
        <span>Sign out</span>
      </button>
    </div>
  );
}
