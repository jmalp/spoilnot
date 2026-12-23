// What someone says into the microphone, as items (DESIGN 5.3), ported from SpokenItems. Both apps run the same
// phrases: app/src/test/resources/spoken-items.txt.
import type { QuantityUnit } from '../pantry/models';
import { NameKey } from '../pantry/rules';
import { PantryMatch } from '../recipes/box';
import { foodPhrases, foodWords } from './aisles';
import { GroceryRules } from './models';

/** [unsure]: they said "maybe" or the like, so it is shown but not chosen. */
export type SpokenItem = { name: string; quantity: number | null; unit: QuantityUnit | null; unsure: boolean };

/** More than this from one sentence is not a grocery list. */
export const MAX_SPOKEN_ITEMS = 40;
const MAX_NAME_WORDS = 5;

const UNIT_WORDS: [string, QuantityUnit][] = [
  ['pounds?|lbs?', 'lb'],
  ['ounces?|oz', 'oz'],
  ['kilograms?|kilos?|kgs?', 'kg'],
  ['grams?|g', 'g'],
  ['milliliters?|millilitres?|ml', 'ml'],
  ['liters?|litres?|l', 'l'],
];
const UNITS = UNIT_WORDS.map(([words]) => words).join('|');
const ONE_CONTAINER =
  'gallon|quart|pint|loaf|bag|jar|can|tin|carton|box|bottle|bunch|head|pack|package|packet|roll|tub|container|case|' +
  'block|stick|tube|piece|slice|clove|bar|cup';
const CONTAINERS =
  'gallons|quarts|pints|loaves|bags|jars|cans|tins|cartons|boxes|bottles|bunches|heads|packs|packages|packets|rolls|' +
  'tubs|containers|cases|blocks|sticks|tubes|pieces|slices|cloves|bars|cups';

const NUMBERS = new Map<string, number>(
  (
    'one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen ' +
    'eighteen nineteen twenty'
  )
    .split(' ')
    .map((w, i) => [w, i + 1]),
);
'thirty forty fifty sixty seventy eighty ninety'.split(' ').forEach((w, i) => NUMBERS.set(w, 30 + i * 10));

const WE = '(?:i|we|you|they)(?: all)?(?: (?:really|just|also|still|definitely))*';
const LIST = '(?:shopping |grocery |groceries )?list';

/** Applied in order to the sentence. "_" holds a name together, and one ending in "_" describes the food after it. */
const BEFORE_NUMBERS: [string, string][] = [
  // Names with a joining word in them.
  ['(mac|macaroni)(?: and| n|&) cheese', '$1_and_cheese'],
  ['half and half', 'half_and_half'],
  ['(pork|franks) and beans', '$1_and_beans'],
  ['(salt and vinegar|sweet and sour|sweet and spicy|bread and butter(?= pickles?)|cookies and cream)', '<join>$1'],
  ['cream of (\\w+)', 'cream_of_$1_'],
  ['no (sugar|salt) added', 'no_$1_added_'],
  ['no pulp', 'no_pulp_'],
  ['(sugar|gluten|dairy|fat|lactose|caffeine|nut) free', '$1_free_'],
  ['(two|2|one|1) percent(?: milk)?', '<percent $1>'],
  ['pound cake', 'pound_cake'],
  // Thinking aloud, and the end.
  ['what else(?: (?:do|did|should) (?:we|i) (?:need|want|get))?', ','],
  ["let me (?:see|think)|let's see|hold on|hang on|(?:just )?(?:one|a) (?:second|sec|moment|minute)", ','],
  ['(?:and )?one (?:more|last) thing', ','],
  [
    "(?:and )?(?:i think |i guess )?(?:that's|that is|that'll be|that will be|that should be|this is) (?:about )?(?:it|all|everything)(?: for now| (?:that )?(?:i|we) need)?",
    ',',
  ],
  ['(?:and )?(?:stuff|things) like that|and (?:stuff|things|so on)|or something(?: like that)?', ','],
  ["i(?:'m| am) (?:at|in) (?:the )?\\w+ (?:and|so|but)", ','],
  ["(?:what's it called|what is it called|whatchamacallit|how do you say)", ','],
  ['(?:hey|okay|ok) (?:google|siri)', ','],
  ['(?:the )?\\w+ ones|the \\w+ one|the (?:\\w+ ){1,3}kind', ''],
  [
    '(?:stuff|things|something|ingredients) (?:for|to make) (?:the |my |our |a )?\\w+(?: (?:night|party|lunch|dinner))?',
    ',',
  ],
  [`${WE} (?:don't|do not) think (?:(?:we|i) (?:have|got)|there's|there is)(?: any| enough)?`, '<yes>'],
  [`${WE} (?:don't|do not) think (?:we|i) need`, '<have>'],
  ['i was (?:going to|gonna) (?:get|buy|add)', '<not>'],
  ['take (\\S+(?: \\S+)?) (?:off|out)(?: of)?(?: (?:the|my|our) (?:shopping |grocery )?list)?', '<not> $1'],
  // Not sure.
  ['i think(?= ,|$)', '<maybe-that>'],
  ['(?:and |but )?if (?:they|you) (?:have|got) (?:it|them|any|some|one)(?= [^\\s,])', '<maybe>'],
  ['(?:do|did) (?:we|i) (?:still )?(?:need|have|want)|should (?:we|i) (?:get|buy|add)', '<maybe>'],
  [
    "(?:but |and )?(?:i(?:'m| am) )?not (?:really |so |too )?sure (?:about|on) (?:that|it|this|them|those)(?: one)?",
    '<maybe-that>',
  ],
  [
    '(?:but |and )?(?:only )?if (?:we|you|i|they) (?:still )?(?:need|want|have) (?:it|them|any|some|one)',
    '<maybe-that>',
  ],
  ["(?:i(?:'m| am) )?not (?:really |so |too )?sure (?:if|whether) (?:we|i) (?:need|want|have)", '<maybe>'],
  ["(?:i(?:'m| am) )?not (?:really |so |too )?sure(?: about)?(?: ,)?(?: but)?(?= (?:maybe|perhaps|possibly) )", ''],
  ["(?:i(?:'m| am) )?not (?:really |so |too )?sure(?: about)?", '<maybe>'],
  ["i (?:don't|do not) know(?: about (?:that|it))?|i dunno", ','],
  [`${WE} (?:could|can|should)(?: really)? use`, '<yes>'],
  [`${WE} (?:might|may|could)(?: also)? (?:need|want|use|get)`, '<maybe>'],
  ['maybe|perhaps|possibly|probably|i guess|i suppose', '<maybe>'],
  // Taking something back. "Don't forget the eggs" asks for them.
  [
    "(?:please )?(?:don't|do not|can't|let's not) forget(?: about)?(?: to)?|remember(?: to)?|make sure(?: to)?",
    '<yes>',
  ],
  ['(?:no )?(?:scratch|forget|cancel|delete|remove|skip|undo) (?:that|it|this)(?: one| last one)?', '<drop>'],
  ['(?:no )?never ?mind(?= (?:the|about) )(?: about)?', '<not>'],
  ['(?:no )?never ?mind', '<drop>'],
  ['(?:scratch|forget|cancel|delete|remove|skip|take off|take out|leave out)(?: about)?', '<not>'],
  // Asking for more because there is none.
  [
    `${WE} (?:have|got|have got) no(?: more)?|there(?:'s| is| are| isn't| is not| aren't) (?:no|any)(?: more)?`,
    '<yes>',
  ],
  [`${WE} (?:don't|do not) have(?: any)?(?: more)?`, '<yes>'],
  [`(?:${WE}|we're|we are|i'm|i am)(?: \\w+)? (?:out of|low on)|running (?:out of|low on)`, '<yes>'],
  ['(?:almost |nearly |all )?(?:out of|low on)', '<yes>'],
  // There is enough.
  ["(?:we're|we are|i'm|i am) (?:good|fine|okay|set|all set) (?:on|for|with)", '<have>'],
  ["(?:don't|do not) (?:get|buy|add|put|need|want|bother with)", '<not>'],
  ['instead of', '<not>'],
  [`${WE} (?:don't|do not|won't) (?:need|want)(?: any)?(?: more)?`, '<have>'],
  [`${WE}(?:'ve)?(?: already)? (?:have|got)(?: enough)?(?! to)`, '<have>'],
  // Changing one's mind.
  ['(?:oh |wait |sorry |actually )*no (?:, )?(?:wait |sorry |actually )?(?:, )?make (?:that|it)', '<fix>'],
  ['(?:actually |wait |sorry )?(?:, )?make (?:that|it)', '<fix>'],
  ['i mean(?:t)?|or rather|(?:oh )?no wait|wait no|no sorry|sorry no', '<fix>'],
  ['no(?= ,)', '<fix>'],
  ['actually|sorry', '<act>'],
  // Asking.
  [`(?:can|could|would|will) you(?: please)?`, '<yes>'],
  [
    'the (?:things|stuff|items) (?:i|we) (?:need|want)(?: to (?:buy|get))?(?: are| is)?|(?:the|my|our) list is',
    '<yes>',
  ],
  [`(?:to|on|onto|in|for|into) (?:the|my|our) ${LIST}`, ''],
  ["i(?:'d| would) (?:really )?(?:like|love)(?: to)?|let me|let's|let us", '<yes>'],
  [
    `${WE}(?:'ll|'re|'m| are| am| will)? ?(?:have to|need to|got to|gotta|gonna|going to|want to|wanna|should|must)`,
    '<yes>',
  ],
  [`${WE}(?:'ll)?(?: will)? (?:need|want)`, '<yes>'],
  ['(?:remind (?:me|us)(?: to)?|restock(?: on)?|stock up on)', '<yes>'],
  ['(?:needs?|wants?|gotta|have to)(?: to)?', '<yes>'],
  ['(?:add|put|buy|get|grab|order|pick up|write down|include|throw in|toss in)(?: me| us)?(?: in)?', '<yes>'],
];

const AFTER_NUMBERS: [string, string][] = [
  ['<percent (?:two|2)>', '2%_milk'],
  ['<percent (?:one|1)>', '1%_milk'],
  ['half (?:an? )?dozen', '6'],
  ['(?:an? )?couple(?: of)?', '2'],
  ['(?:an? )?dozen(?: of)?', '12'],
  [`half (?:an? |of an? )?(${UNITS})`, '0.5 $1'],
  [`(?:an? )?quarter (?:of an? |an? )?(${UNITS})`, '0.25 $1'],
  [`an? (${UNITS})(?= of | and a half | ,|$)`, '1 $1'],
  ['half(?: an?| of an?)?', ''],
  ['(\\d[\\d.]*) (?:or|to) (\\d[\\d.]*)', '$2'],
  ['(\\d[\\d.]*)(?: more)? of (?:them|those|these|each)', '<count> $1'],
  ['(\\d[\\d.]*) more', '$1'],
  ['\\d+ (?:things|items)', ','],
  ['(\\d[\\d.]*) of (?:the|those|these)', '$1'],
  // What it comes in: "two loaves of bread" is 2, "a loaf" or "a six pack" is just bread.
  [`(?:\\d[\\d.]* )?(?:${ONE_CONTAINER}) of`, ','],
  [`(\\d[\\d.]*) (?:(?:big|large|small|little) )?(?:${CONTAINERS})(?: of)?(?= [^\\s,<])(?! (?:and|or|plus) )`, '$1'],
  [`(?:${CONTAINERS}) of`, ','],
  // Who or what it's for.
  [
    'for (?:the |my |our |his |her |this |a )?\\w+(?: (?:night|party|lunch|lunches|dinner|salad|day|week|weekend|morning))?',
    '',
  ],
  ['no(?= \\d)', '<act>'],
  ['(?:but )?(?:no|not)(?: any| more)?', '<not>'],
  // Noise.
  [
    'u+m+|u+h+|uhm+|h+m+|er+m?|ah+|oh+|okay|ok|alright|all right|well|so basically|basically|honestly|literally|you know|' +
      'i think|like|just|about|around|please|thank you|thanks|hey|hi|yeah|yes|yep|right|wait|definitely|really|' +
      'left|only|regular|normal|kind of|sort of|lots of|a lot of|plenty of|a bunch of|a few|today|tomorrow',
    ' ',
  ],
  ['so|but|because', '<but>'],
  ['or', '<or>'],
  ['and|plus|then|also|&', '<and>'],
  ['a little(?: bit of)?|a|an|the|some|any|more|another|few|my|our', '<a>'],
];

const compile = (rules: [string, string][]): [RegExp, string][] =>
  rules.map(([pattern, to]) => [new RegExp(`(?<=^| )(?:${pattern})(?= |$)`, 'gi'), to]);
const FIRST = compile(BEFORE_NUMBERS);
const SECOND = compile(AFTER_NUMBERS);
const apply = (text: string, rules: [RegExp, string][]): string =>
  rules.reduce((t, [pattern, to]) => t.replace(pattern, to).replace(/ {2,}/g, ' '), text);

/** "twenty four" is 24 and "two and a half" 2.5; a dozen of them is counted here too. */
function countNumbers(text: string): string {
  const out: string[] = [];
  let tens = false;
  for (const word of text.replace(/(?<=^| )an? hundred(?= |$)/gi, '100').split(' ')) {
    const n = NUMBERS.get(word.toLowerCase());
    const last = Number(out.at(-1));
    if (n !== undefined) {
      if (tens && n < 10) out[out.length - 1] = String(last + n);
      else out.push(String(n));
      tens = n >= 20;
      continue;
    }
    if (/^hundred$/i.test(word) && last > 0) out[out.length - 1] = String(last * 100);
    else if (/^dozens?$/i.test(word) && last > 0) out[out.length - 1] = String(last * 12);
    else if (/^\d+\/\d+$/.test(word)) {
      const [a, b] = word.split('/').map(Number) as [number, number];
      if (b > 0) out.push(String((Number.isInteger(last) && last > 0 ? Number(out.pop()) : 0) + a / b));
    } else out.push(word);
    tens = false;
  }
  return out
    .join(' ')
    .replace(/(?<=^| )(\d+) and a half(?= |$)/g, '$1.5')
    .replace(new RegExp(`(?<=^| )(?:an?) (${UNITS}) and a half(?= |$)`, 'gi'), '1.5 $1')
    .replace(new RegExp(`(?<=^| )(\\d+) (${UNITS}) and a half(?= |$)`, 'gi'), '$1.5 $2');
}

/** Things a kitchen buys that have no aisle of their own, and names of more than one word. */
const MORE_NAMES = (
  'pizza,salsa,jelly,hummus,pickle,olive,tofu,granola,bacon,gum,cherry,coconut,pumpkin,cilantro,burger,hot dog,soup,' +
  'pancake mix,milk chocolate,dark chocolate,chocolate milk,chocolate chip,chocolate chip cookie,chocolate bar,' +
  'chocolate cake,chocolate ice cream,rice cake,rice noodle,rice vinegar,rice flour,bread roll,bread crumb,bun,' +
  'garlic bread,garlic powder,cheese stick,string cheese,cream cheese,almond milk,oat milk,soy milk,almond butter,' +
  'egg white,corn tortilla,corn bread,corn dog,flour tortilla,ice cube,ice pop,turkey bacon,tea bag,coffee creamer,' +
  'coffee filter,vegetable oil,coconut oil,beef jerky,ham steak,bean sprout,pasta salad,fruit salad,potato salad,' +
  'fruit snack,cereal bar,granola bar,candy bar,beer bread,butter lettuce,paper towel,toilet paper,dish soap,' +
  'hand soap,body wash,soap,detergent,laundry detergent,fabric softener,trash bag,garbage bag,sandwich bag,shampoo,' +
  'conditioner,toothpaste,toothbrush,deodorant,bleach,sponge,napkin,tissue,foil,aluminum foil,plastic wrap,' +
  'parchment paper,paper plate,battery,light bulb,diaper,wipe,baby wipe,baby food,cat litter,dog food,cat food,' +
  'dog treat,mayo,guacamole,ramen,tater tot,french fry,waffle,pancake,seltzer,lemonade,tequila,vodka,' +
  'oregano,cinnamon,cumin,paprika,garlic salt,sour patch kid,almond,walnut,peanut,cashew,raisin,quinoa,turmeric,taco shell,taco,' +
  'eggplant,chocolate syrup,cheddar cheese,mozzarella cheese,parmesan cheese,feta cheese,swiss cheese,coke,' +
  'peanut butter cup,hot dog bun,hamburger bun,hot sauce,hot chocolate,cat treat'
).split(',');
/** Described by the word before them, whatever it is: "chicken broth". */
const KINDS = new Set('broth stock sauce soup paste dressing powder seasoning mix'.split(' '));
/** After meat: "chicken breast". */
const CUTS = new Set(
  'breast thigh wing leg drumstick tender nugget sausage noodle salad burger patty strip jerky pie rib chop loin'.split(
    ' ',
  ),
);
/** Fruit and the like that name another food when said in the singular: "banana bread". */
const FLAVORS = new Set(
  (
    'apple banana orange lemon lime grape strawberry blueberry raspberry cherry peach mango pineapple tomato potato ' +
    'carrot coconut pumpkin zucchini egg olive'
  ).split(' '),
);
const FLAVORED = new Set(
  'bread juice noodle chip cake muffin pie yogurt jam jelly oil vinegar milk butter flour tea water roll bar soda'.split(
    ' ',
  ),
);
const MEATS = new Set('chicken beef pork turkey ham lamb fish salmon tuna'.split(' '));
/** They describe the food after them. */
const KEPT = new Set(['frozen', 'canned', 'tinned']);

/** The words of a name in the form names are compared in, so "cookies" and "cookie" meet. */
const stems = (name: string): string => foodWords(name).map(PantryMatch.stem).join(' ');
const stemSet = (words: Iterable<string>) => new Set([...words].map(stems));
const [KIND, CUT, FLAVOR, FLAVORED_KIND, MEAT] = [KINDS, CUTS, FLAVORS, FLAVORED, MEATS].map(stemSet) as [
  Set<string>,
  Set<string>,
  Set<string>,
  Set<string>,
  Set<string>,
];
const BUILT_IN = stemSet([...foodPhrases(), ...MORE_NAMES].filter((p) => !KEPT.has(p)));

/** Words said in a row, cut into the foods they name: "chicken breast ground beef" is two. */
function cut(words: string[], known: Set<string>): string[] {
  const keys = words.map((w) => (w.includes('_') ? w : stems(w) || w));
  const plural = (i: number) => /s$/i.test(words[i]!) && foodWords(words[i]!)[0] !== words[i]!.toLowerCase();
  const foods: string[][] = [];
  let open: string[] = []; // Words that only describe what comes next, so far.
  let last = -1; // The last word of the food before, while something may still join it.
  let i = 0;
  while (i < words.length) {
    let size = 0;
    for (let n = Math.min(4, words.length - i); n > 0 && size === 0; n--) {
      const phrase = keys.slice(i, i + n).join(' ');
      if (known.has(phrase) || BUILT_IN.has(phrase) || (n === 1 && /_/.test(phrase) && !phrase.endsWith('_'))) size = n;
    }
    const key = keys[i]!;
    const before = last < 0 ? null : keys[last]!;
    if (before !== null && open.length === 0 && !plural(last)) {
      const joins =
        KIND.has(key) ||
        (MEAT.has(before) && CUT.has(key)) ||
        (CUT.has(before) && KIND.has(key)) ||
        (FLAVOR.has(before) && FLAVORED_KIND.has(key));
      if (joins && size <= 1) {
        foods.at(-1)!.push(words[i]!);
        last = i++;
        continue;
      }
    }
    if (size === 0) {
      open.push(words[i++]!);
      continue;
    }
    foods.push([...open, ...words.slice(i, i + size)]);
    open = [];
    i += size;
    last = i - 1;
  }
  if (open.length > 0) {
    // "cheese curls": one unknown word at the end belongs to the food before it, unless that was a plural.
    if (open.length === 1 && last === words.length - 2 && last >= 0 && !plural(last)) foods.at(-1)!.push(open[0]!);
    else foods.push(open);
  }
  return foods.map((f) => f.join(' '));
}

/** Left over from a sentence, never an item by themselves. */
const LEFTOVERS = new Set(
  (
    'i we you they he she it that this them those these me us is are was were be been am do does did can could would ' +
    'should will shall may of to with for in on at from by as if than there here who what when where why how which ' +
    "i'm we're you're they're i'll we'll i've we've that's it's there's don't let have has had got get go going went " +
    'know guess mean thinking said say says told see look think remember tell ask one ones thing things stuff ' +
    'something kids wife husband mom dad partner roommate shoot man dude gosh god wow alexa siri google much many too very now again already list groceries ' +
    'grocery shopping store'
  ).split(' '),
);

const leftover = (word: string) => LEFTOVERS.has(word.toLowerCase());

const sameFood = (name: string) => PantryMatch.wordList(name).join(' ');

/**
 * Items from a spoken sentence. It leaves out the words around them ("so I would like to add to the list"), follows a
 * change of mind ("no, make that three"), and marks what they weren't sure about. [products] are the household's own
 * names, which are never cut in two.
 */
export function spokenItems(text: string, products: string[] = []): SpokenItem[] {
  const known = stemSet(products.filter((p) => foodWords(p).length > 0));
  const plain = NameKey.plainSpaces(text)
    .replace(/[\u2018\u2019]/g, "'")
    .replace(/½/g, ' 1/2')
    .replace(/¼/g, ' 1/4')
    .replace(/¾/g, ' 3/4')
    .replace(/[<>_]/g, ' ')
    .replace(/(\d)[.,](?=\d)/g, '$1.')
    .replace(/[,;:!?"()\u2013\u2014]|\.(?!\d)| - /g, ' , ')
    .replace(/ {2,}/g, ' ')
    .trim();
  const joined = apply(plain, FIRST).replace(/<join>(\S+) and (\S+)/gi, (_, a: string, b: string) => `${a}_and_${b}_`);
  const tokens = apply(countNumbers(joined), SECOND)
    .replace(/</g, ' <')
    .replace(/>/g, '> ')
    .split(' ')
    .filter((t) => t !== '');

  const items: SpokenItem[] = [];
  let run: string[] = [];
  let count: { n: number; unit: QuantityUnit | null } | null = null;
  let maybe = false;
  let not = false;
  let have = false;
  let fix: 'fix' | 'act' | null = null;
  let wasNot = false;
  let counting = false; // "five of them": the next number is about the item before.

  const add = (name: string, quantity: number | null, unit: QuantityUnit | null) => {
    const key = sameFood(name);
    if (key === '') return;
    const at = items.findIndex((i) => sameFood(i.name) === key);
    wasNot = not || have;
    if (wasNot) {
      if (at >= 0) items.splice(at, 1);
    } else if (at >= 0) {
      const old = items[at]!;
      items[at] = {
        name: quantity === null ? old.name : name,
        quantity: quantity ?? old.quantity,
        unit: quantity === null ? old.unit : unit,
        unsure: old.unsure && maybe,
      };
    } else {
      const old = fix === 'fix' ? items.pop() : undefined;
      items.push({
        name,
        quantity: quantity ?? old?.quantity ?? null,
        unit: quantity === null ? (old?.unit ?? null) : unit,
        unsure: maybe,
      });
    }
    maybe = false;
    not = false;
    fix = null;
  };
  const flush = () => {
    if (run.length > 0) {
      while (run.length > 0 && leftover(run[0]!)) run.shift();
      while (run.length > 0 && leftover(run.at(-1)!)) run.pop();
      cut(run, known).forEach((name, i) =>
        add(
          name
            .replace(/_+$/, '')
            .replace(/_+( |$)/g, '$1')
            .replace(/_/g, ' '),
          i === 0 ? (count?.n ?? null) : null,
          i === 0 ? (count?.unit ?? null) : null,
        ),
      );
      if (run.length > 0) count = null;
      run = [];
    }
  };
  /** A number with nothing after it is about the item before: "eggs, a dozen". */
  const settle = () => {
    flush();
    const last = items.at(-1);
    if (count && last && (fix !== null || last.quantity === null)) {
      items[items.length - 1] = { ...last, quantity: count.n, unit: count.unit };
      fix = null;
      maybe = false; // "milk, maybe two": the milk is certain.
    }
    count = null;
  };
  const unsureLast = () => {
    const last = items.at(-1);
    if (last) items[items.length - 1] = { ...last, unsure: true };
  };

  tokens.forEach((token, i) => {
    const next = tokens[i + 1];
    const separates = (t: string | undefined) => t === undefined || t === ',' || t === '<and>' || t === '<but>';
    switch (token) {
      case ',':
        settle();
        have = false;
        break;
      case '<and>':
      case '<a>':
        flush();
        break;
      case '<but>':
      case '<yes>':
        settle();
        have = false;
        not = false;
        break;
      case '<or>':
        settle();
        if (wasNot) not = true;
        else maybe = true;
        break;
      case '<maybe>': {
        const afterItem = run.some((w) => !leftover(w));
        settle();
        if (afterItem && separates(next)) unsureLast();
        else maybe = true;
        break;
      }
      case '<maybe-that>':
        settle();
        unsureLast();
        break;
      case '<drop>':
        settle();
        items.pop();
        break;
      case '<not>':
        settle();
        not = true;
        fix = null;
        break;
      case '<have>':
        settle();
        have = true;
        fix = null;
        break;
      case '<fix>':
      case '<act>':
        if (run.length === 0) count = null;
        flush();
        count = null;
        fix = token === '<fix>' ? 'fix' : 'act';
        break;
      case '<count>': {
        flush();
        counting = true;
        break;
      }
      default: {
        const number = /^(\d+(?:\.\d+)?)([a-z]*)$/i.exec(token);
        const attached = number?.[2] ? UNIT_WORDS.find(([w]) => new RegExp(`^(?:${w})$`, 'i').test(number[2]!)) : null;
        if (number && (number[2] === '' || attached)) {
          flush();
          const n = Number(number[1]);
          count = n > 0 ? { n, unit: attached?.[1] ?? null } : null;
          if (counting) settle();
          counting = false;
          break;
        }
        const unit =
          run.length === 0 && count !== null && count.unit === null && !tokens[i - 1]!.startsWith('<')
            ? UNIT_WORDS.find(([w]) => new RegExp(`^(?:${w})$`, 'i').test(token))
            : undefined;
        if (unit) count = { n: count!.n, unit: unit[1] };
        else run.push(token);
      }
    }
  });
  settle();
  if (maybe) unsureLast();
  return items
    .map((i) => {
      const name = NameKey.clean(i.name).slice(0, GroceryRules.MAX_NAME_LENGTH).trim();
      // A long run of words the app doesn't know is more likely talk than food.
      return { ...i, name, unsure: i.unsure || name.split(' ').length > MAX_NAME_WORDS };
    })
    .filter((i) => i.name !== '')
    .slice(0, MAX_SPOKEN_ITEMS);
}
