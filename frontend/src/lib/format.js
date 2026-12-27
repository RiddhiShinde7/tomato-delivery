const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 });
const time = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit' });

export const formatMoney = (amount) => rupees.format(amount).replace(/\.00$/, '');
export const formatTime = (date) => time.format(new Date(date));
export const formatKm = (km) => (km < 1 ? `${Math.round(km * 1000)} m` : `${km.toFixed(1)} km`);
export const formatItems = (items) => items.map((item) => `${item.quantity} × ${item.name}`).join(', ');
