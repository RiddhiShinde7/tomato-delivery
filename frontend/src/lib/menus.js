// The brief has no menu API, so menus live here. The order request carries each item's price.
const item = (name, price, about, veg = true) => ({ name, price, about, veg });

const MENUS = {
  'Spice Route Kitchen': {
    cuisine: 'North Indian',
    colour: '#ffd9b0',
    dish: 'curry',
    items: [
      item('Paneer butter masala', 240, 'Soft paneer in a mild tomato and butter gravy'),
      item('Chicken biryani', 280, 'Long-grain rice, slow-cooked with whole spices', false),
      item('Dal makhani', 190, 'Black lentils simmered overnight'),
      item('Butter naan', 50, 'One piece, from the tandoor'),
      item('Mango lassi', 90, 'Thick yoghurt with Alphonso mango'),
    ],
  },
  'Dosa Corner': {
    cuisine: 'South Indian',
    colour: '#cfe6c8',
    dish: 'dosa',
    items: [
      item('Masala dosa', 110, 'Crisp dosa filled with spiced potato'),
      item('Ghee roast dosa', 130, 'Paper-thin and extra crisp'),
      item('Idli sambar', 80, 'Three steamed idlis with sambar and chutney'),
      item('Medu vada', 70, 'Two pieces with coconut chutney'),
      item('Filter coffee', 40, 'Strong, milky and frothy'),
    ],
  },
  'Napoli Slice': {
    cuisine: 'Pizza',
    colour: '#ffc9bd',
    dish: 'pizza',
    items: [
      item('Margherita', 320, 'Tomato, mozzarella and basil'),
      item('Farmhouse', 380, 'Peppers, onion, mushroom and corn'),
      item('Pepperoni', 440, 'Pork pepperoni and extra mozzarella', false),
      item('Garlic bread', 160, 'Four pieces with herb butter'),
      item('Tiramisu', 220, 'Coffee-soaked sponge and mascarpone'),
    ],
  },
};

const DEFAULT_MENU = {
  cuisine: 'Home-style',
  colour: '#cfe0ee',
  dish: 'thali',
  items: [
    item('Veg thali', 180, 'Two curries, dal, rice, roti and salad'),
    item('Chicken curry with rice', 220, 'Home-style curry', false),
    item('Veg fried rice', 150, 'With seasonal vegetables'),
    item('Gulab jamun', 70, 'Two pieces'),
  ],
};

export const menuFor = (restaurantName) => MENUS[restaurantName] ?? DEFAULT_MENU;
