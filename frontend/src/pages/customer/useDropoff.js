import { useStoredState } from '../../lib/useStoredState';

const DEFAULT_DROPOFF = { lat: 12.9698, lng: 77.6005 };

/** Where the customer wants food delivered, remembered between orders. */
export const useDropoff = () => useStoredState('tomato-dropoff', DEFAULT_DROPOFF);
