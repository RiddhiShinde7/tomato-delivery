import L from 'leaflet';
import { useEffect, useRef } from 'react';
import { CircleMarker, MapContainer, Marker, TileLayer, Tooltip, useMap, useMapEvents } from 'react-leaflet';
import { CITY_CENTRE } from '../lib/geo';

const DRAWINGS = {
  restaurant: '<path d="M4 10v10h16V10M3 10l2-6h14l2 6M3 10h18M9 20v-5h6v5"/>',
  home: '<path d="m3 11 9-8 9 8M5 9.500V21h14V9.500M10 21v-6h4v6"/>',
  rider: '<circle cx="5.500" cy="17" r="3.500"/><circle cx="18.500" cy="17" r="3.500"/><path d="M12 17v-4l-3-3 4-3 2 3h3"/>',
};

const pin = (kind) =>
  L.divIcon({
    className: `pin pin--${kind}`,
    html: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${DRAWINGS[kind]}</svg>`,
    iconSize: [36, 36],
  });
const PINS = { restaurant: pin('restaurant'), home: pin('home'), rider: pin('rider') };

/** Zooms to show every marker when markers appear or go, or the map changes size, but not when one moves. */
function FitToMarkers({ markers }) {
  const map = useMap();
  const latest = useRef(markers);
  useEffect(() => {
    latest.current = markers;
  });

  const shown = markers.map((marker) => marker.id).join();
  useEffect(() => {
    function fit() {
      map.invalidateSize({ animate: false });
      const positions = latest.current.map((marker) => marker.position);
      if (positions.length > 0) map.fitBounds(L.latLngBounds(positions), { padding: [48, 48], maxZoom: 15 });
    }
    const observer = new ResizeObserver(fit); // also runs once at the start
    observer.observe(map.getContainer());
    return () => observer.disconnect();
  }, [map, shown]);
  return null;
}

function ReportClicks({ onPick }) {
  useMapEvents({ click: ({ latlng }) => onPick({ lat: latlng.lat, lng: latlng.lng }) });
  return null;
}

/**
 * @param markers [{ id, kind: 'restaurant' | 'home' | 'rider', position, label }]
 * @param dots    [{ id, position, tone: 'free' | 'busy', label }], for showing many riders at once
 * @param onPick  called with the position when the map is tapped
 * @param fillsScreen the page around the map does not scroll, so one finger can move the map
 */
export function CityMap({ markers = [], dots = [], onPick, label, fillsScreen = false }) {
  return (
    <div className="map" role="region" aria-label={label}>
      <MapContainer
        center={CITY_CENTRE}
        zoom={13}
        scrollWheelZoom={false}
        dragging={fillsScreen || !L.Browser.mobile} // otherwise one finger scrolls the page, and two move the map
      >
        <TileLayer
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        />
        {markers.map(({ id, kind, position, label: text }) => (
          <Marker key={id} position={position} icon={PINS[kind]} alt={text}>
            <Tooltip direction="top" offset={[0, -18]}>{text}</Tooltip>
          </Marker>
        ))}
        {dots.map(({ id, position, tone, label: text }) => (
          <CircleMarker key={id} center={position} radius={7} className={`dot dot--${tone}`}>
            <Tooltip direction="top">{text}</Tooltip>
          </CircleMarker>
        ))}
        <FitToMarkers markers={markers} />
        {onPick && <ReportClicks onPick={onPick} />}
      </MapContainer>
    </div>
  );
}
