const KM_PER_DEGREE = 111.2;

/** Where the demo restaurants are. */
export const CITY_CENTRE = { lat: 12.972, lng: 77.612 };

/** Accurate enough inside one city. */
export function distanceKm(from, to) {
  const north = (to.lat - from.lat) * KM_PER_DEGREE;
  const east = (to.lng - from.lng) * KM_PER_DEGREE * Math.cos((from.lat * Math.PI) / 180);
  return Math.hypot(north, east);
}

/** Moves a point towards a target by a distance, stopping at the target. */
export function moveTowards(from, target, stepKm) {
  const distance = distanceKm(from, target);
  if (distance <= stepKm) return target;
  const share = stepKm / distance;
  return { lat: from.lat + (target.lat - from.lat) * share, lng: from.lng + (target.lng - from.lng) * share };
}
