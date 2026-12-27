import { ErrorNote } from '../../components/ErrorNote';
import { formatKm, formatMoney } from '../../lib/format';
import { distanceKm } from '../../lib/geo';
import { useAction } from '../../lib/useAction';
import { useSecondsUntil } from '../../lib/useSecondsUntil';
import { useSession } from '../../session/SessionContext';

const OFFER_SECONDS = 30;

/** @param onTheWay the rider is already collecting another order from this restaurant */
export function OfferCard({ offer, position, onTheWay, onChange }) {
  const { api, user } = useSession();
  const secondsLeft = useSecondsUntil(offer.expires_at);
  const accept = useAction(async () => {
    try {
      await api(`/api/riders/${user.id}/offers/${offer.offer_id}/accept`, { method: 'POST' });
    } finally {
      await onChange();
    }
  });
  const expired = secondsLeft === 0;

  return (
    <article className="offer">
      <header>
        <h2>New order from {offer.restaurant_name}</h2>
        <strong className="offer__time">{secondsLeft}s</strong>
      </header>
      <div className="offer__bar" aria-hidden="true">
        <span style={{ transform: `scaleX(${Math.min(1, secondsLeft / OFFER_SECONDS)})` }} />
      </div>
      {onTheWay && <p><strong>Same restaurant as the order you are collecting.</strong></p>}
      <p>
        {position && `${formatKm(distanceKm(position, offer.pickup))} to the restaurant, then `}
        {formatKm(distanceKm(offer.pickup, offer.dropoff))} to the customer. Order value {formatMoney(offer.total)}.
      </p>
      <button className="button button--wide" disabled={accept.busy || expired} onClick={() => accept.run()}>
        {expired ? 'Offer expired' : 'Accept'}
      </button>
      <ErrorNote message={accept.error} />
    </article>
  );
}
