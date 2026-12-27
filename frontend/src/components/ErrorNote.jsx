import { CircleAlert } from 'lucide-react';

export function ErrorNote({ message }) {
  if (!message) return null;
  return (
    <p className="error-note" role="alert">
      <CircleAlert size={18} aria-hidden="true" />
      {message}
    </p>
  );
}
