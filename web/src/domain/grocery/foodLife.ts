// How long a food usually keeps, and where, before the household has a date of its own for it (DESIGN 5.2), ported
// from FoodLife: cautious days for common foods, else the category's. A food counts only in its own category, so
// "potato chips" aren't potatoes.
import { defaultLocationFor, type Category, type Location } from '../pantry/models';
import { ShelfLife } from '../pantry/rules';
import { foodWords } from './aisles';

type Entry = { category: Category; location: Location; days: number };
const FOODS = new Map<string, Entry>();
const put = (category: Category, location: Location, foods: Record<string, number>) =>
  Object.entries(foods).forEach(([food, days]) => FOODS.set(food, { category, location, days }));
put('produce', 'fridge', {
  spinach: 5,
  arugula: 5,
  salad: 5,
  lettuce: 7,
  kale: 7,
  herb: 7,
  cilantro: 7,
  parsley: 7,
  basil: 5,
  mint: 7,
  strawberry: 5,
  raspberry: 3,
  blueberry: 10,
  berry: 4,
  grape: 10,
  mushroom: 7,
  asparagus: 4,
  broccoli: 7,
  cauliflower: 7,
  cucumber: 7,
  'bell pepper': 10,
  zucchini: 7,
  'green bean': 7,
  corn: 3,
  carrot: 28,
  celery: 14,
  cabbage: 28,
  beet: 21,
  radish: 14,
  ginger: 28,
  scallion: 7,
  leek: 10,
  apple: 28,
  orange: 21,
  lemon: 21,
  lime: 21,
});
put('produce', 'pantry', {
  potato: 30,
  'sweet potato': 21,
  onion: 30,
  garlic: 60,
  shallot: 30,
  banana: 5,
  avocado: 4,
  tomato: 7,
  mango: 5,
  peach: 4,
  plum: 4,
  pear: 5,
  pineapple: 4,
  melon: 7,
  watermelon: 7,
});
put('dairy', 'fridge', {
  milk: 7,
  'half and half': 7,
  cream: 7,
  'cottage cheese': 7,
  'sour cream': 14,
  yogurt: 14,
  yoghurt: 14,
  kefir: 14,
  creamer: 14,
  mozzarella: 14,
  feta: 14,
  cheese: 21,
  cheddar: 28,
  egg: 28,
  butter: 60,
  parmesan: 60,
});
put('meat_fish', 'fridge', {
  chicken: 2,
  turkey: 2,
  fish: 2,
  salmon: 2,
  cod: 2,
  shrimp: 2,
  prawn: 2,
  'ground beef': 2,
  mince: 2,
  sausage: 2,
  beef: 3,
  pork: 3,
  steak: 3,
  lamb: 3,
  ham: 5,
  bacon: 7,
  chorizo: 7,
  salami: 21,
});
put('bakery', 'pantry', {
  croissant: 2,
  baguette: 2,
  muffin: 3,
  cake: 3,
  bread: 5,
  loaf: 5,
  bun: 5,
  roll: 5,
  bagel: 5,
  pita: 5,
  naan: 5,
  tortilla: 14,
});
const LONGEST_FIRST = [...FOODS.keys()].sort(
  (a, b) => b.split(' ').length * 100 + b.length - (a.split(' ').length * 100 + a.length),
);

function entry(name: string, category: Category): Entry | null {
  const text = ` ${foodWords(name).join(' ')} `;
  const food = LONGEST_FIRST.find((f) => text.includes(` ${f} `) && FOODS.get(f)!.category === category);
  return food === undefined ? null : FOODS.get(food)!;
}

export const FoodLife = {
  /** Food that keeps for longer than this gets no estimated date: a guess would call good rice expired one day. */
  MAX_ESTIMATE_DAYS: 90,
  /** Where a new product goes: potatoes and bananas in the pantry, other produce in the fridge. */
  location: (name: string, category: Category): Location =>
    entry(name, category)?.location ?? defaultLocationFor(category),
  /** Usual days in [location], or null when nothing is known. */
  days(name: string, category: Category, location: Location): number | null {
    const food = entry(name, category);
    return food?.location === location ? food.days : ShelfLife.defaultDays(category, location);
  },
  /** `days` as a date nobody typed (DESIGN 5.3), or null for food that keeps for months. */
  estimate(name: string, category: Category, location: Location): number | null {
    const days = FoodLife.days(name, category, location);
    return days !== null && days <= FoodLife.MAX_ESTIMATE_DAYS ? days : null;
  },
};
