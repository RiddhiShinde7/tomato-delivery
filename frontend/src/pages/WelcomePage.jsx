import { useState } from 'react';
import { CityMap } from '../components/CityMap';
import { ErrorNote } from '../components/ErrorNote';
import { FoodArt } from '../components/FoodArt';
import { Logo } from '../components/Logo';
import { ROLE_NAMES, RoleIcon } from '../components/RoleIcon';
import { CITY_CENTRE } from '../lib/geo';
import { useAction } from '../lib/useAction';
import { useSession } from '../session/SessionContext';

const PORTALS = [
  { role: 'CUSTOMER', theme: 'customer', text: 'Order a meal and follow the rider' },
  { role: 'RESTAURANT', theme: 'kitchen', text: 'Accept orders and send them out' },
  { role: 'RIDER', theme: 'rider', text: 'Accept offers and deliver' },
  { role: 'ADMIN', theme: 'admin', text: 'Watch the whole city' },
];

export function WelcomePage() {
  const { demo } = useSession();
  return (
    <div className="theme-customer welcome">
      <header className="welcome__intro">
        <div>
          <Logo />
          <h1>Hot food, and a rider you can follow.</h1>
          <p>Order from kitchens near you and watch your meal cross the city, live on the map.</p>
        </div>
        <FoodArt dish="curry" className="welcome__food" />
      </header>
      <div className="welcome__panels">
        <AccountPanel />
        {demo && <DemoPanel demo={demo} />}
      </div>
    </div>
  );
}

function DemoPanel({ demo }) {
  const { signIn } = useSession();
  const enter = useAction((email) => signIn(email, demo.password));
  return (
    <section className="card">
      <h2>Quick sign-in</h2>
      <p className="muted">
        Try a demo account, no password needed. To see several at work together, open this page in another tab for each.
      </p>
      <ErrorNote message={enter.error} />
      <ul className="portals">
        {PORTALS.map(({ role, theme, text }) => (
          <li key={role} className={`portal-card theme-${theme}`}>
            <RoleIcon role={role} size={26} />
            <h3>{ROLE_NAMES[role]}</h3>
            <p>{text}</p>
            <div>
              {demo.accounts.filter((account) => account.role === role).map(({ name, email }) => (
                <button key={email} disabled={enter.busy} onClick={() => enter.run(email)}>
                  {name}
                </button>
              ))}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}

function AccountPanel() {
  const [isNew, setIsNew] = useState(false);
  return (
    <section className="card">
      <h2>{isNew ? 'Create an account' : 'Sign in'}</h2>
      {isNew ? <RegisterForm /> : <SignInForm />}
      <p className="muted welcome__swap">
        {isNew ? 'Already have an account?' : 'New to Tomato?'}{' '}
        <button className="link" onClick={() => setIsNew(!isNew)}>
          {isNew ? 'Sign in' : 'Create an account'}
        </button>
      </p>
    </section>
  );
}

function SignInForm() {
  const { signIn } = useSession();
  const submit = useAction((form) => signIn(form.get('email').trim(), form.get('password')));
  return (
    <form onSubmit={(event) => handleSubmit(event, submit.run)}>
      <Field label="Email" name="email" type="email" autoComplete="email" />
      <Field label="Password" name="password" type="password" autoComplete="current-password" />
      <ErrorNote message={submit.error} />
      <button className="button button--wide" disabled={submit.busy}>
        {submit.busy ? 'Signing in…' : 'Sign in'}
      </button>
    </form>
  );
}

function RegisterForm() {
  const { register } = useSession();
  const [role, setRole] = useState('CUSTOMER');
  const [location, setLocation] = useState(CITY_CENTRE);
  const submit = useAction((form) =>
    register({
      name: form.get('name').trim(),
      email: form.get('email').trim(),
      password: form.get('password'),
      role,
      ...(role === 'RESTAURANT' && { location }),
    }),
  );
  return (
    <form onSubmit={(event) => handleSubmit(event, submit.run)}>
      <fieldset className="choices">
        <legend>I am a</legend>
        {['CUSTOMER', 'RESTAURANT', 'RIDER'].map((option) => (
          <label key={option} className="choices__option">
            <input type="radio" name="role" checked={role === option} onChange={() => setRole(option)} />
            <span>{ROLE_NAMES[option]}</span>
          </label>
        ))}
      </fieldset>
      <Field label={role === 'RESTAURANT' ? 'Restaurant name' : 'Name'} name="name" autoComplete="name" maxLength={100} />
      <Field label="Email" name="email" type="email" autoComplete="email" />
      <Field label="Password (8 characters or more)" name="password" type="password" autoComplete="new-password" minLength={8} maxLength={72} />
      {role === 'RESTAURANT' && (
        <div className="field">
          <span>Location: tap the map to place your restaurant</span>
          <CityMap
            label="Choose the restaurant's location"
            markers={[{ id: 'restaurant', kind: 'restaurant', position: location, label: 'Your restaurant' }]}
            onPick={setLocation}
          />
        </div>
      )}
      <ErrorNote message={submit.error} />
      <button className="button button--wide" disabled={submit.busy}>
        {submit.busy ? 'Creating account…' : 'Create account'}
      </button>
    </form>
  );
}

function Field({ label, ...input }) {
  return (
    <label className="field">
      <span>{label}</span>
      <input required {...input} />
    </label>
  );
}

function handleSubmit(event, run) {
  event.preventDefault();
  run(new FormData(event.currentTarget));
}
